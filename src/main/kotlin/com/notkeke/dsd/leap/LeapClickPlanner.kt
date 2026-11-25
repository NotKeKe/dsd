package com.notkeke.dsd.leap

import com.notkeke.dsd.core.chat.ChatNormalizer
import com.notkeke.dsd.core.util.Clock

/**
 * One container slot as the overlay sees it: its index plus the item's hover name.
 *
 * The Minecraft side builds these from `menu.slots[11..15]`, so the matching rules below stay pure.
 */
data class SlotName(val index: Int, val hoverName: String)

/** What a click on a leap card should do. */
sealed interface LeapAction {

    /** Nothing to do: the card is empty, or the player has no matching container slot. */
    data object Ignore : LeapAction

    /** The player is dead; announce it and do not click. */
    data object Dead : LeapAction

    /**
     * Click [slotIndex] and, when [message] is not `null`, send it to the configured channel.
     */
    data class Leap(val slotIndex: Int, val message: String?) : LeapAction
}

/**
 * Decides which container slot a leap card addresses.
 *
 * Ported from Odin's `LeapMenu.leapTo` (BSD-3-Clause) — see NOTICE. Odin compares the text after the
 * first space; DSD's spec generalises that to "the hover name ends with the player name", which also
 * matches Hypixel's `Teleport to <name>` items.
 */
object LeapClickPlanner {

    /**
     * Index of the first slot in [slots] whose hover name ends with [name] (case-insensitive, after
     * colour codes are stripped), or `null` when there is none.
     */
    fun slotFor(slots: List<SlotName>, name: String): Int? {
        val wanted = name.trim()
        if (wanted.isEmpty()) return null
        return slots.firstOrNull { slot ->
            ChatNormalizer.strip(slot.hoverName).trim().endsWith(wanted, ignoreCase = true)
        }?.index
    }

    /**
     * The action for clicking [player]'s card.
     *
     * @param template the configured leap message template (`{name}` is the only token).
     * @param sendOnClick `leap.sendOnClick` — when `false` the click still happens, no message is sent.
     */
    fun plan(
        player: DungeonPlayer,
        slots: List<SlotName>,
        template: String,
        sendOnClick: Boolean,
    ): LeapAction {
        if (player.isEmpty) return LeapAction.Ignore
        if (player.isDead) return LeapAction.Dead

        val slotIndex = slotFor(slots, player.name) ?: return LeapAction.Ignore
        val message = if (sendOnClick) LeapTemplate.render(template, player.name) else null
        return LeapAction.Leap(slotIndex, message)
    }
}

/**
 * Suppresses repeated activations of the same player with an injected [Clock].
 *
 * `docs/spec/leap.md` §4: repeat activations for the same player within 500 ms are ignored.
 */
class LeapClickGate(private val clock: Clock, private val windowMillis: Long = WINDOW_MILLIS) {

    private val lastActivation = mutableMapOf<String, Long>()

    /** Records an activation of [name] and reports whether it should be performed. */
    fun allow(name: String): Boolean {
        val now = clock.nowMillis()
        val previous = lastActivation[name]
        if (previous != null && now - previous < windowMillis) return false
        lastActivation[name] = now
        return true
    }

    fun reset() = lastActivation.clear()

    companion object {
        const val WINDOW_MILLIS: Long = 500L
    }
}
