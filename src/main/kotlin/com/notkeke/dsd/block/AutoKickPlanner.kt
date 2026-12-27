package com.notkeke.dsd.block

import com.notkeke.dsd.core.config.BlockEntry
import com.notkeke.dsd.core.config.BlockKickMode
import com.notkeke.dsd.core.text.RichText
import java.time.Instant

/** What the block feature should do for one blocked party-finder join. */
sealed interface KickPlan {
    /** Auto-kick: send the optional party kick line, then run [kickCommand] after the delay. */
    data class Auto(val message: String?, val kickCommand: String) : KickPlan

    /**
     * Manual kick: send the optional party [message], print [notice], and let its HERE link run
     * the kick only when clicked.
     */
    data class Manual(val notice: RichText, val message: String?) : KickPlan
}

/**
 * Pure decision for block-list enforcement.
 *
 * Kept free of Minecraft/clock access so the whole "kick or not, and with which two commands"
 * policy is testable: off mode, an unlisted player or the local player yield `null`.
 */
object AutoKickPlanner {

    fun plan(
        playerName: String,
        localPlayerName: String?,
        entry: BlockEntry?,
        mode: BlockKickMode,
        sendKickLine: Boolean,
        informReason: Boolean,
        now: Instant,
    ): KickPlan? {
        if (mode == BlockKickMode.OFF || entry == null) return null
        val name = playerName.trim()
        if (name.isEmpty()) return null
        if (!localPlayerName.isNullOrBlank() && name.equals(localPlayerName.trim(), ignoreCase = true)) return null

        val addedAt = parseAddedAt(entry.addedAt) ?: now
        val message = if (sendKickLine) KickLine.text(name, entry.reason, informReason, addedAt) else null
        return when (mode) {
            BlockKickMode.OFF -> null
            BlockKickMode.MANUAL -> KickPlan.Manual(ManualKickNotice.build(name, entry, addedAt), message)
            BlockKickMode.AUTO -> KickPlan.Auto(message = message, kickCommand = "party kick $name")
        }
    }

    private fun parseAddedAt(raw: String): Instant? =
        runCatching { Instant.parse(raw.trim()) }.getOrNull()
}
