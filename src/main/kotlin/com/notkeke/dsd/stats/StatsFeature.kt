package com.notkeke.dsd.stats

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.core.chat.ChatBus
import com.notkeke.dsd.core.chat.ChatEvent
import com.notkeke.dsd.core.config.ConfigStore
import com.notkeke.dsd.core.net.HttpClient
import com.notkeke.dsd.core.text.RichText
import com.notkeke.dsd.core.text.Span
import com.notkeke.dsd.core.text.TextColor
import com.notkeke.dsd.core.text.TextStyle
import com.notkeke.dsd.core.util.Clock
import com.notkeke.dsd.mc.McChat
import com.notkeke.dsd.mc.McContainerScan
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

/**
 * The stats display feature: reacts to party-finder joins, prints the seven-line block, and gives the
 * settings UI a manual [search].
 *
 * It is the only stats file that knows about Minecraft: the lookup itself is pure, the NBT decode goes
 * through `mc/McContainerScan`, and printing goes through `mc/McChat` (which hops to the client
 * thread). Work is always launched off the client thread, and every failure is caught and logged —
 * nothing escapes a chat handler or a coroutine.
 */
object StatsFeature {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var config: ConfigStore? = null
    private var service: StatsService? = null
    private var localPlayerName: () -> String? = { runCatching { Dsd.mc.user.name }.getOrNull() }

    /**
     * Subscribes to the chat bus. Safe to call once from the mod initialiser; a second call is ignored
     * so the same join cannot be printed twice.
     *
     * @param localPlayerName allows a caller (and tests) to supply the local name explicitly.
     */
    fun init(
        config: ConfigStore,
        http: HttpClient,
        chatBus: ChatBus,
        clock: Clock = Clock.SYSTEM,
        localPlayerName: () -> String? = { runCatching { Dsd.mc.user.name }.getOrNull() },
    ) {
        if (service != null) return
        this.config = config
        this.service = StatsService(http, config, clock)
        this.localPlayerName = localPlayerName

        chatBus.subscribe { routed ->
            routed.events.forEach { event ->
                if (event is ChatEvent.PartyFinderJoin) onPartyFinderJoin(event)
            }
        }
    }

    /** Manual search from the settings UI: same pipeline and output as a party-finder join. */
    suspend fun search(rawName: String) {
        val name = rawName.trim()
        try {
            val lines = withContext(Dispatchers.Default) { lookupLines(name) }
            McChat.lines(lines)
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            Dsd.logger.error("[DSD] stats search for {} failed", name, error)
            printError("Error processing $name: ${error.message ?: error.javaClass.simpleName}")
        }
    }

    /** Prints the bundled sample block; no network access, safe from the settings UI. */
    fun debugRenderSample() {
        runCatching { McChat.lines(StatsFormatter.format(StatsSample.stats())) }
            .onFailure { error -> Dsd.logger.error("[DSD] could not render the sample stats", error) }
    }

    /** Drops the API caches, e.g. after the user changes the API key. */
    fun clearCaches() {
        runCatching { service?.clearCaches() }
    }

    private fun onPartyFinderJoin(event: ChatEvent.PartyFinderJoin) {
        val store = config ?: return
        if (!store.config.stats.onPartyFinderJoin) return
        val self = localPlayerName()
        if (self != null && self.equals(event.playerName, ignoreCase = true)) return
        lookupInBackground(event.playerName)
    }

    private fun lookupInBackground(name: String) {
        scope.launch { search(name) }
    }

    private suspend fun lookupLines(name: String): List<RichText> {
        val store = config ?: return listOf(errorLine("Error processing $name: stats display is not initialised"))
        val lookup = service ?: return listOf(errorLine("Error processing $name: stats display is not initialised"))
        return when (val result = lookup.lookup(name)) {
            is ParseResult.Success -> formatLines(store, result.value)
            is ParseResult.Failure -> listOf(errorLine(result.message))
        }
    }

    private fun formatLines(store: ConfigStore, stats: PlayerDungeonStats): List<RichText> {
        val decoded = stats.copy(
            armor = McContainerScan.scanArmor(stats.armorPayload),
            items = ItemScanner.count(McContainerScan.scanItems(stats.itemPayloads), stats.pets),
        )
        val statsConfig = store.config.stats
        return StatsFormatter.format(
            decoded,
            showFloorHover = statsConfig.showFloorHover,
            showArmorHover = statsConfig.showArmorHover,
            showOwnedHover = statsConfig.showOwnedHover,
        )
    }

    private fun printError(message: String) {
        McChat.line(errorLine(message))
    }

    /** `DSD (StatsDisplay)> ` — aqua `DSD`, grey ` (StatsDisplay)`, aqua `> `, red text. */
    private fun errorLine(message: String): RichText = RichText.of(
        Span("DSD", TextStyle(color = TextColor.AQUA)),
        Span(" (StatsDisplay)", TextStyle(color = TextColor.GRAY)),
        Span("> ", TextStyle(color = TextColor.AQUA)),
        Span(message, TextStyle(color = TextColor.RED)),
    )
}
