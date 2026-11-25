package com.notkeke.dsd.leap

import com.notkeke.dsd.core.chat.ChatBus
import com.notkeke.dsd.core.chat.ChatEvent
import com.notkeke.dsd.core.chat.RoutedChat
import com.notkeke.dsd.core.config.ConfigStore
import com.notkeke.dsd.core.config.LeapChannel
import com.notkeke.dsd.core.config.LeapConfig
import org.slf4j.LoggerFactory

/**
 * Everything in a leap message that is consumed.
 *
 * The Minecraft layer implements it (party command vs. plain chat); tests implement it to observe what
 * would have been sent.
 */
fun interface LeapOutput {
    fun send(channel: LeapChannel, message: String)

    companion object {
        /** Sink used until the Minecraft layer installs the real one. */
        val NOOP: LeapOutput = LeapOutput { _, _ -> }
    }
}

/**
 * Owns the leap feature's state: the teammate roster, the party tracker and the leap announcements.
 *
 * Ported from Odin's `LeapMenu` (BSD-3-Clause) — see NOTICE. Odin keeps everything in one feature
 * object bound to its event bus; DSD splits it so this part stays free of Minecraft types and only the
 * overlay in `mc/` touches the game.
 *
 * Wiring: `DsdMod` calls [init] with the config store and chat bus; `mc/McLeapOverlay.register()`
 * drives [updateTeammates] from the tab list, opens the overlay, and installs the [LeapOutput].
 */
object LeapFeature {

    private val logger = LoggerFactory.getLogger(LeapFeature::class.java)

    private var config: ConfigStore? = null
    private var output: LeapOutput = LeapOutput.NOOP
    private var subscription: AutoCloseable? = null
    private var localName: String? = null

    private val roster = TeammateRoster { localName }

    /** Party state built from the same chat bus; exposed for the UI and future features. */
    val party: PartyTracker = PartyTracker { localName }

    /** `true` once [init] ran. */
    val isActive: Boolean
        get() = config != null

    /**
     * Subscribes the feature to [chatBus] and resets any state left over from a previous world.
     * Safe to call more than once: the previous subscription is closed first.
     */
    fun init(config: ConfigStore, chatBus: ChatBus) {
        subscription?.close()
        this.config = config
        localName = null
        roster.clear()
        party.reset()
        subscription = runCatching { chatBus.subscribe(::onChat) }
            .onFailure { logger.warn("[DSD] leap feature could not subscribe to chat", it) }
            .getOrNull()
    }

    /** Installs the sender used for leap messages; called by the Minecraft layer. */
    fun installOutput(sink: LeapOutput) {
        output = sink
    }

    /** Live leap settings (defaults when the feature is not initialised yet). */
    fun settings(): LeapConfig = config?.config?.leap ?: LeapConfig()

    /** Teammates from the last tab-list update, local player excluded. */
    fun currentTeammates(): List<DungeonPlayer> = roster.current()

    /** The four overlay slots, sorted by `leap.sorting` and padded with [DungeonPlayer.EMPTY]. */
    fun slots(): List<DungeonPlayer> {
        val leap = settings()
        return LeapSorter.sort(currentTeammates(), leap.sorting, leap.customOrder)
    }

    /**
     * Replaces the teammate snapshot from the tab list.
     *
     * @param localPlayerName the client's own name, excluded from the snapshot; omit to keep the last
     *   known one (Hypixel lists the local player among the dungeon teammates).
     */
    fun updateTeammates(lines: List<String>, localPlayerName: String? = null) {
        if (localPlayerName != null) localName = localPlayerName
        runCatching { roster.update(lines) }
            .onFailure { logger.warn("[DSD] leap teammate update failed", it) }
    }

    /** Clears the world-scoped state (roster, party); the config and output stay installed. */
    fun onWorldUnload() {
        runCatching {
            roster.clear()
            party.reset()
            localName = null
        }.onFailure { logger.warn("[DSD] leap state reset failed", it) }
    }

    /**
     * `leap.announceOnManualLeap`: announce a manual `/p warp`-style leap detected in chat
     * (`You have teleported to <name>!`).
     */
    fun onManualTeleport(playerName: String) {
        val leap = settings()
        if (!leap.announceOnManualLeap) return
        if (!isInDungeon()) return

        val message = LeapTemplate.render(leap.template, playerName)
        if (message.isBlank()) return
        send(leap.channel, message)
    }

    /**
     * `true` while dungeon teammates are visible in the tab list.
     *
     * The tab-list entries are themselves the dungeon signal until a dedicated dungeon tracker lands;
     * the overlay is only ever opened from a `Spirit Leap` screen, which does not exist outside one.
     */
    fun isInDungeon(): Boolean = roster.current().isNotEmpty()

    private fun send(channel: LeapChannel, message: String) {
        runCatching { output.send(channel, message) }
            .onFailure { logger.warn("[DSD] leap message could not be sent", it) }
    }

    private fun onChat(routed: RoutedChat) {
        runCatching {
            party.onChat(routed.text)
            routed.events.forEach { event ->
                if (event is ChatEvent.TeleportedTo) onManualTeleport(event.playerName)
            }
        }.onFailure { logger.warn("[DSD] leap chat handler failed", it) }
    }
}
