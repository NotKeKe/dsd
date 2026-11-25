package com.notkeke.dsd.leap

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/**
 * Tab-list parsing, straight from `docs/spec/leap.md` §1.
 *
 * The tab list is the only source of leap-menu teammates (DSD read `latest.log`; we read game state).
 */
class TeammateParserTest {

    @Test
    fun `parses a class level written as a roman numeral`() {
        val player = TeammateParser.parseTabLine("[30] Keke (Archer XL)")

        assertEquals(DungeonPlayer("Keke", DungeonClass.ARCHER, 40, false), player)
    }

    @Test
    fun `parses a rank prefix`() {
        val player = TeammateParser.parseTabLine("[1] [VIP] Bob (Tank III)")

        assertEquals(DungeonPlayer("Bob", DungeonClass.TANK, 3, false), player)
    }

    /**
     * Real Hypixel ranks carry symbols (`[MVP+]`, `[MVP++]`), so the rank prefix accepts any short
     * bracket token (`docs/spec/leap.md` §1).
     */
    @ParameterizedTest
    @ValueSource(strings = ["[VIP]", "[MVP+]", "[MVP++]", "[YOUTUBE]", "[MINISTER]"])
    fun `parses a rank prefix containing symbols`(rank: String) {
        val player = TeammateParser.parseTabLine("[30] $rank Keke (Archer XL)")

        assertEquals(DungeonPlayer("Keke", DungeonClass.ARCHER, 40, false), player)
    }

    @Test
    fun `parses a line without a rank`() {
        val player = TeammateParser.parseTabLine("[27] Xx_Keke_99 (Healer IX)")

        assertEquals(DungeonPlayer("Xx_Keke_99", DungeonClass.HEALER, 9, false), player)
    }

    @Test
    fun `parses a numeric class level`() {
        val player = TeammateParser.parseTabLine("[27] Keke (Mage 30)")

        assertEquals(DungeonPlayer("Keke", DungeonClass.MAGE, 30, false), player)
    }

    @Test
    fun `class tokens are case insensitive`() {
        val player = TeammateParser.parseTabLine("[5] Keke (berserk V)")

        assertEquals(DungeonPlayer("Keke", DungeonClass.BERSERK, 5, false), player)
    }

    @Test
    fun `dead players have no class and no level`() {
        val player = TeammateParser.parseTabLine("[30] Keke (DEAD)")

        assertEquals(DungeonPlayer("Keke", DungeonClass.EMPTY, -1, true), player)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "Area: The Catacombs (F7)",
            "Dungeon: The Catacombs (F7)",
            "Keke (Archer XL)",
            "[30] Keke",
            "[30] Keke (NotAClass)",
            "[30] Keke (Archer ???)",
            "[30] [SUPERLONG] Keke (Archer XL)",
            "Party (2)",
            "",
        ],
    )
    fun `returns null for lines that are not a teammate line`(line: String) {
        assertNull(TeammateParser.parseTabLine(line))
    }

    @Test
    fun `does not treat the local player line differently - exclusion is the caller's job`() {
        val player = TeammateParser.parseTabLine("[40] Keke (Mage L)")

        assertEquals("Keke", player?.name)
        assertTrue(player?.clazz == DungeonClass.MAGE)
        assertEquals(50, player?.level)
    }

    @Test
    fun `a missing class level degrades to -1 instead of dropping the player`() {
        val player = TeammateParser.parseTabLine("[30] Keke (Archer)")

        assertEquals(DungeonPlayer("Keke", DungeonClass.ARCHER, -1, false), player)
    }
}
