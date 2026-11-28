package com.notkeke.dsd.leap

import com.notkeke.dsd.core.config.LeapSorting

/**
 * Orders the parsed teammates into the four leap-menu slots.
 *
 * Ported from Odin (BSD-3-Clause) — see NOTICE. The `ODIN` mode is Odin's `odinSorting`: every player
 * tries their class's default quadrant in ascending class priority (BERSERK, TANK, then the tied
 * ARCHER/HEALER/MAGE in tab-list order — see [DungeonClass.priority]), so TANK defends quadrant 3 and
 * MAGE has to wait for the second round, which fills the still-empty quadrants in order. The `DSD`
 * mode is the same algorithm with one change: when the local player is an archer, BERSERK and MAGE
 * swap their default quadrants (BERSERK→0, MAGE→1), so a standard party reads BERSERK, MAGE, HEALER,
 * TANK in slots 0-3. With any other local class, or an unknown one, it is identical to `ODIN`.
 * Every mode returns exactly four entries so the overlay can address quadrants by index; missing
 * players are [DungeonPlayer.EMPTY].
 */
object LeapSorter {

    /** Number of leap-menu quadrants. */
    const val SLOTS: Int = 4

    fun sort(
        players: List<DungeonPlayer>,
        mode: LeapSorting,
        customOrder: List<String> = emptyList(),
        selfClass: DungeonClass? = null,
    ): List<DungeonPlayer> = when (mode) {
        LeapSorting.ODIN -> odinSorting(players)
        LeapSorting.DSD -> dsdSorting(players, selfClass)
        LeapSorting.CLASS -> pad(players.sortedWith(compareBy({ it.clazz.ordinal }, { it.name })))
        LeapSorting.NAME -> pad(players.sortedBy { it.name })
        LeapSorting.CUSTOM -> pad(players.sortedBy { customIndex(it.name, customOrder) })
        LeapSorting.NONE -> pad(players)
    }

    /**
     * `DSD`: Odin's algorithm, except that an archer's party maps BERSERK to quadrant 0 and MAGE to
     * quadrant 1 — so with a tank present the slots read BERSERK, MAGE, HEALER, TANK. Any other local
     * class (or an unknown one) is plain [odinSorting].
     */
    private fun dsdSorting(players: List<DungeonPlayer>, selfClass: DungeonClass?): List<DungeonPlayer> =
        if (selfClass == DungeonClass.ARCHER) {
            odinSorting(players) { clazz ->
                when (clazz) {
                    DungeonClass.BERSERK -> 0
                    DungeonClass.MAGE -> 1
                    else -> clazz.defaultQuadrant
                }
            }
        } else {
            odinSorting(players)
        }

    private fun odinSorting(
        players: List<DungeonPlayer>,
        quadrantOf: (DungeonClass) -> Int = { it.defaultQuadrant },
    ): List<DungeonPlayer> {
        val slots = MutableList(SLOTS) { DungeonPlayer.EMPTY }
        val secondRound = mutableListOf<DungeonPlayer>()

        for (player in players.sortedBy { it.clazz.priority }) {
            val quadrant = quadrantOf(player.clazz)
            if (slots[quadrant].isEmpty) slots[quadrant] = player else secondRound += player
        }

        for (player in secondRound) {
            val free = slots.indexOfFirst { it.isEmpty }
            if (free < 0) break
            slots[free] = player
        }
        return slots
    }

    /** First [SLOTS] entries, padded with [DungeonPlayer.EMPTY] — never more, never fewer. */
    private fun pad(players: List<DungeonPlayer>): List<DungeonPlayer> =
        List(SLOTS) { index -> players.getOrElse(index) { DungeonPlayer.EMPTY } }

    /** Position in the configured custom order (case-insensitive); unknown names sort last. */
    private fun customIndex(name: String, customOrder: List<String>): Int =
        customOrder.indexOfFirst { it.equals(name, ignoreCase = true) }.takeIf { it >= 0 } ?: Int.MAX_VALUE
}
