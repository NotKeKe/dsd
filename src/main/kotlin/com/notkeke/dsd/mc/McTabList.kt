package com.notkeke.dsd.mc

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.core.chat.ChatNormalizer
import net.minecraft.client.multiplayer.PlayerInfo
import net.minecraft.world.entity.player.PlayerSkin

/**
 * The player-info ("tab") list, as plain strings.
 *
 * This is the leap feature's only game-state source: [displayNames] returns the formatted entries that
 * [com.notkeke.dsd.leap.TeammateParser] understands, and [skinOf] resolves the head texture for the
 * overlay. Nothing here parses or deduces anything — that stays in the pure layer.
 */
object McTabList {

    /**
     * Display names of the listed players, in tab-list order, with `§` formatting removed.
     *
     * Entries without a display name are skipped, exactly like Odin's
     * `entries().mapNotNull { it.displayName?.string }`.
     */
    fun displayNames(): List<String> {
        val connection = Dsd.mc.connection ?: return emptyList()
        return connection.onlinePlayers.mapNotNull { info ->
            info.tabListDisplayName?.string?.let(ChatNormalizer::strip)
        }
    }

    /** The client player's name, `null` before login. */
    fun localName(): String? = Dsd.mc.player?.gameProfile?.name

    /** Skin of [name] for the card head, `null` when the player is not in the tab list. */
    fun skinOf(name: String): PlayerSkin? = playerInfo(name)?.skin

    fun playerInfo(name: String): PlayerInfo? = Dsd.mc.connection?.getPlayerInfo(name)
}
