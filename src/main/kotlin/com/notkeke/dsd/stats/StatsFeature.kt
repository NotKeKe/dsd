package com.notkeke.dsd.stats

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.core.chat.ChatBus
import com.notkeke.dsd.core.chat.ChatEvent
import com.notkeke.dsd.core.config.ConfigStore
import com.notkeke.dsd.core.net.HttpClient
import com.notkeke.dsd.core.text.RichText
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
 * The stats display feature: reacts to party-finder joins, prints the eight-line block (seven data
 * lines plus the closing dash rule), and gives the settings UI and `/dsd search <player>` a manual
 * [search].
 *
 * It is the only stats file that knows about Minecraft: the lookup and message sequence live in
 * [StatsSearchRunner], the NBT decode goes through `mc/McContainerScan`, and every line goes through
 * the [printer] seam, which is `mc/McChat` in game (it hops to the client thread). Work is always
 * launched off the client thread, and every failure is caught and logged — nothing escapes a chat
 * handler or a coroutine.
 */
object StatsFeature {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    private var config: ConfigStore? = null
    private var service: StatsService? = null
    private var runner: StatsSearchRunner? = null
    private var localPlayerName: () -> String? = { runCatching { Dsd.mc.user.name }.getOrNull() }

    /** Printing seam: `McChat` in game, a collector in tests. */
    private var printer: (List<RichText>) -> Unit = { lines -> McChat.lines(lines) }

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
        if (runner != null) return
        this.config = config
        this.service = StatsService(http, config, clock)
        this.localPlayerName = localPlayerName
        this.runner = StatsSearchRunner(
            config = config,
            service = this.service!!,
            print = ::printLines,
            compose = ::decodeStats,
        )

        chatBus.subscribe { routed ->
            routed.events.forEach { event ->
                if (event is ChatEvent.PartyFinderJoin) onPartyFinderJoin(event)
            }
        }
    }

    /**
     * Manual search from `/dsd search <player>` or the settings UI: announces
     * `Searching for <name>...` and then prints the stats block or the error line.
     */
    suspend fun search(rawName: String) {
        runLookup(rawName) { active -> active.search(rawName) }
    }

    /** Prints the bundled sample block; no network access, safe from the settings UI. */
    fun debugRenderSample() {
        runCatching { printLines(StatsFormatter.format(StatsSample.stats())) }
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
        // Automatic display must never announce a search.
        scope.launch { runLookup(event.playerName) { active -> active.display(event.playerName) } }
    }

    private suspend fun runLookup(rawName: String, block: suspend (StatsSearchRunner) -> Unit) {
        val name = rawName.trim()
        val active = runner
        if (active == null) {
            printLines(listOf(StatsMessages.error("Error processing $name: stats display is not initialised")))
            return
        }
        try {
            withContext(Dispatchers.Default) { block(active) }
        } catch (cancellation: CancellationException) {
            throw cancellation
        } catch (error: Throwable) {
            Dsd.logger.error("[DSD] stats lookup for {} failed", name, error)
            printLines(listOf(StatsMessages.error("Error processing $name: ${error.message ?: error.javaClass.simpleName}")))
        }
    }

    private fun printLines(lines: List<RichText>) {
        printer(lines)
    }

    /** Adds the decoded armour and owned/missing items to the parsed stats. */
    private fun decodeStats(stats: PlayerDungeonStats): PlayerDungeonStats = stats.copy(
        armor = McContainerScan.scanArmor(stats.armorPayload),
        items = ItemScanner.count(McContainerScan.scanItems(stats.itemPayloads), stats.pets),
    )
}
