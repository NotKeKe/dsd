package com.notkeke.dsd.leap

/**
 * Parses one player-info (tab) list display name into a [DungeonPlayer].
 *
 * Ported from Odin (BSD-3-Clause) — see NOTICE. Odin reads the same tab-list lines in
 * `DungeonUtils.getDungeonTeammates`; this is the pure, stateless part of it.
 *
 * A Hypixel dungeon tab-list entry looks like
 * `[30] [MVP+] Keke (Archer XL)` — dungeon level, optional rank prefix, name, class and class level.
 * Every other line in the tab list (`Area: …`, `Dungeon: …`, parties, the server name, …) does not
 * match the pattern and yields `null`.
 *
 * The class level is normally a roman numeral (`XL` → 40); plain digits are accepted too, and an
 * unparsable level degrades to `-1` instead of dropping the player.
 */
object TeammateParser {

    /**
     * `docs/spec/leap.md` §1, verbatim. Groups: 1 dungeon level, 2 name, 3 class, 4 class level.
     *
     * The rank prefix accepts any short bracket token (`[VIP]`, `[MVP+]`, `[MVP++]`, `[YOUTUBE]`), not
     * only `\w` characters — Hypixel's `+` ranks are the common case in the dungeon tab list.
     */
    private val TAB_LINE =
        Regex("""^\[(\d+)] (?:\[[^\]]{1,8}] ?)*(\w+) .*?\((\w+)(?: (\w+))*\)$""")

    private const val DEAD_TOKEN = "DEAD"

    /** `null` when [line] is not a teammate line (or names a class Hypixel does not have). */
    fun parseTabLine(line: String): DungeonPlayer? {
        val match = TAB_LINE.find(line) ?: return null
        val name = match.groupValues[2]
        val classToken = match.groupValues[3]
        val levelToken = match.groupValues[4]

        if (classToken.equals(DEAD_TOKEN, ignoreCase = true)) {
            return DungeonPlayer(name, DungeonClass.EMPTY, -1, isDead = true)
        }

        val clazz = DungeonClass.of(classToken) ?: return null
        return DungeonPlayer(name, clazz, levelOf(levelToken), isDead = false)
    }

    /** Digits win; otherwise roman numerals (`XL` → 40); anything else (including empty) is -1. */
    private fun levelOf(token: String): Int {
        if (token.isEmpty()) return -1
        token.toIntOrNull()?.let { return it }
        return romanToInt(token.uppercase())
    }

    private val ROMAN_VALUES = mapOf(
        'I' to 1,
        'V' to 5,
        'X' to 10,
        'L' to 50,
        'C' to 100,
        'D' to 500,
        'M' to 1000,
    )

    /** Standard subtractive roman numerals; `-1` when the token is not a roman numeral. */
    private fun romanToInt(token: String): Int {
        if (token.isEmpty() || token.any { it !in ROMAN_VALUES }) return -1
        var total = 0
        var previous = 0
        for (symbol in token.reversed()) {
            val value = ROMAN_VALUES.getValue(symbol)
            total += if (value < previous) -value else value
            previous = maxOf(previous, value)
        }
        return total
    }
}
