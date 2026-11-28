package com.notkeke.dsd.leap

import com.notkeke.dsd.core.text.TextColor

/**
 * Dungeon class of a party member, with the presentation/sorting data Odin's leap menu uses.
 *
 * Ported from Odin (BSD-3-Clause) — see NOTICE. The constants keep DSD's own order (the ordinal drives
 * `LeapSorting.CLASS` and [PLAYABLE]); Odin's placement order lives in [priority] instead, so a class
 * may sort before another that is declared after it. `EMPTY` is the "no player in this slot" sentinel,
 * not a class a player can have.
 *
 * @property color chat colour of the class (the card title/panel colour - see `leap.cardBackground`).
 * @property defaultQuadrant quadrant the ODIN sorting puts the class in (0 top-left, 1 top-right,
 *   2 bottom-left, 3 bottom-right) — ARCHER→0, BERSERK→1, HEALER→2, MAGE→3, TANK→3.
 * @property priority Odin's placement order (`docs/spec/leap.md` §2): BERSERK first (0), TANK second
 *   (1), then ARCHER, HEALER and MAGE tied (2), so ties keep the tab-list order. When several classes
 *   claim one default quadrant the lower value defends it: TANK outranks MAGE for quadrant 3, so MAGE
 *   is the one that spills into the second round.
 */
enum class DungeonClass(
    val color: TextColor,
    val defaultQuadrant: Int,
    val priority: Int,
) {
    ARCHER(TextColor.GOLD, 0, 2),
    BERSERK(TextColor.DARK_RED, 1, 0),
    HEALER(TextColor.LIGHT_PURPLE, 2, 2),
    MAGE(TextColor.AQUA, 3, 2),
    TANK(TextColor.DARK_GREEN, 3, 1),
    EMPTY(TextColor.WHITE, 0, 0),
    ;

    /** `true` for the five real classes, `false` for [EMPTY]. */
    val isPlayable: Boolean
        get() = this != EMPTY

    companion object {
        /** The five real classes in keybind order (1-5 in `LeapKeybindMode.CLASS`). */
        val PLAYABLE: List<DungeonClass> = listOf(ARCHER, BERSERK, HEALER, MAGE, TANK)

        /** Case-insensitive lookup of a tab-list class token; `null` when it is not a real class. */
        fun of(token: String): DungeonClass? =
            entries.firstOrNull { it.name.equals(token, ignoreCase = true) }?.takeIf { it != EMPTY }
    }
}

/**
 * One party member as the leap menu sees them.
 *
 * Ported from Odin (BSD-3-Clause) — see NOTICE. Kept to the four fields DSD's leap menu needs:
 * the stats feature has its own, richer, model.
 *
 * @property level class level from the tab list, `-1` when unknown (e.g. a dead player).
 */
data class DungeonPlayer(
    val name: String,
    val clazz: DungeonClass,
    val level: Int,
    val isDead: Boolean,
) {
    /** `true` for the [EMPTY] padding entry. */
    val isEmpty: Boolean
        get() = clazz == DungeonClass.EMPTY && name == EMPTY.name

    companion object {
        /** Padding entry used to keep the leap menu at exactly four slots. */
        val EMPTY: DungeonPlayer = DungeonPlayer("Empty", DungeonClass.EMPTY, 0, false)
    }
}
