package com.notkeke.dsd.block

import com.notkeke.dsd.core.config.BlockEntry
import java.time.Instant

/** What the block feature should send for one party-finder join; `message` is absent when off. */
data class KickPlan(val message: String?, val kickCommand: String)

/**
 * Pure decision for block-list enforcement.
 *
 * Kept free of Minecraft/clock access so the whole "kick or not, and with which two commands"
 * policy is testable: disabled auto-kick, an unlisted player or the local player yield `null`.
 */
object AutoKickPlanner {

    fun plan(
        playerName: String,
        localPlayerName: String?,
        entry: BlockEntry?,
        autoKick: Boolean,
        sendKickLine: Boolean,
        informReason: Boolean,
        now: Instant,
    ): KickPlan? {
        if (!autoKick || entry == null) return null
        val name = playerName.trim()
        if (name.isEmpty()) return null
        if (!localPlayerName.isNullOrBlank() && name.equals(localPlayerName.trim(), ignoreCase = true)) return null

        val addedAt = parseAddedAt(entry.addedAt) ?: now
        val message = if (sendKickLine) KickLine.text(name, entry.reason, informReason, addedAt) else null
        return KickPlan(message = message, kickCommand = "party kick $name")
    }

    private fun parseAddedAt(raw: String): Instant? =
        runCatching { Instant.parse(raw.trim()) }.getOrNull()
}
