package com.notkeke.dsd.parity

import com.notkeke.dsd.core.config.LeapSorting
import com.notkeke.dsd.leap.DungeonClass
import com.notkeke.dsd.leap.DungeonPlayer
import com.notkeke.dsd.leap.LeapSorter
import com.notkeke.dsd.leap.LeapTemplate
import com.notkeke.dsd.leap.TeammateParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Golden parity tests for the leap menu (`docs/spec/leap.md` §1–§2, §5).
 *
 * `leap.DungeonClass` is the menu enum and additionally has `EMPTY` for padded quadrants. Every sort
 * mode returns exactly four slots; padding is `DungeonPlayer("Empty", EMPTY, 0, false)`.
 */
class LeapParityTest {

    private fun player(name: String, clazz: DungeonClass, level: Int = 30) =
        DungeonPlayer(name, clazz, level, isDead = false)

    private fun real(sorted: List<DungeonPlayer>): List<String> =
        sorted.filter { it.clazz != DungeonClass.EMPTY }.map { it.name }

    /** `docs/spec/leap.md` §2: every mode returns exactly 4 slots, EMPTY-padded. */
    private fun assertPadded(sorted: List<DungeonPlayer>) {
        assertEquals(4, sorted.size)
        val padding = sorted.filter { it.clazz == DungeonClass.EMPTY }
        assertTrue(padding.all { it.name == "Empty" && it.level == 0 && !it.isDead })
    }

    // -------------------------------------------------------------- parsing

    @Test
    fun `a ranked tab line is parsed into a teammate`() {
        assertEquals(
            DungeonPlayer("ParityTester", DungeonClass.MAGE, 25, isDead = false),
            TeammateParser.parseTabLine("[31] [MVP+] ParityTester (Mage 25)"),
        )
    }

    @Test
    fun `a symbol rank in the tab line is tolerated`() {
        assertEquals(
            DungeonPlayer("ParityTester", DungeonClass.MAGE, 25, isDead = false),
            TeammateParser.parseTabLine("[31] [MVP++] ParityTester (Mage 25)"),
        )
    }

    @Test
    fun `an unranked tab line is parsed into a teammate`() {
        assertEquals(
            DungeonPlayer("ParityTester", DungeonClass.ARCHER, 30, isDead = false),
            TeammateParser.parseTabLine("[3] ParityTester (Archer 30)"),
        )
    }

    @Test
    fun `the DEAD class token marks a dead teammate`() {
        val dead = TeammateParser.parseTabLine("[1] ParityTester (DEAD)")

        assertEquals("ParityTester", dead!!.name)
        assertTrue(dead.isDead)
        assertEquals(DungeonClass.EMPTY, dead.clazz, "DEAD is not a class; it is an empty slot flag")
    }

    @Test
    fun `lines without the tab layout are not teammates`() {
        assertNull(TeammateParser.parseTabLine("ParityTester (Mage 25)"))
        assertNull(TeammateParser.parseTabLine("[31] ParityTester (Mage 25) trailing"))
        assertNull(TeammateParser.parseTabLine("garbage"))
    }

    // -------------------------------------------------------------- sorting

    @Test
    fun `ODIN sorting always returns exactly four quadrants padded with EMPTY`() {
        val sorted = LeapSorter.sort(emptyList(), LeapSorting.ODIN, emptyList())

        assertPadded(sorted)
        assertTrue(sorted.all { it.clazz == DungeonClass.EMPTY })
    }

    @Test
    fun `ODIN sorting sends a second player of the same class to the first free quadrant`() {
        val first = player("First", DungeonClass.ARCHER)
        val second = player("Second", DungeonClass.ARCHER)

        val sorted = LeapSorter.sort(listOf(first, second), LeapSorting.ODIN, emptyList())

        assertEquals(listOf("First", "Second"), real(sorted))
        assertPadded(sorted)
    }

    @Test
    fun `ODIN sorting pads a partially filled team`() {
        val healer = player("Healer", DungeonClass.HEALER)

        val sorted = LeapSorter.sort(listOf(healer), LeapSorting.ODIN, emptyList())

        assertEquals(
            listOf(null, null, "Healer", null),
            sorted.map { if (it.clazz == DungeonClass.EMPTY) null else it.name },
        )
        assertPadded(sorted)
    }

    @Test
    fun `CLASS sorting orders by class ordinal and then name`() {
        val tank = player("zed", DungeonClass.TANK)
        val berserk = player("bob", DungeonClass.ARCHER)
        val archer = player("alice", DungeonClass.ARCHER)

        val sorted = LeapSorter.sort(listOf(tank, berserk, archer), LeapSorting.CLASS, emptyList())

        assertEquals(listOf("alice", "bob", "zed"), real(sorted))
        assertPadded(sorted)
    }

    @Test
    fun `NAME sorting is alphabetical`() {
        val carol = player("carol", DungeonClass.TANK)
        val alice = player("alice", DungeonClass.MAGE)
        val bob = player("bob", DungeonClass.ARCHER)

        val sorted = LeapSorter.sort(listOf(carol, alice, bob), LeapSorting.NAME, emptyList())

        assertEquals(listOf("alice", "bob", "carol"), real(sorted))
        assertPadded(sorted)
    }

    @Test
    fun `CUSTOM sorting uses the configured order and puts unknown names last`() {
        val alice = player("Alice", DungeonClass.MAGE)
        val bob = player("Bob", DungeonClass.ARCHER)
        val carol = player("Carol", DungeonClass.TANK)

        val sorted = LeapSorter.sort(listOf(alice, bob, carol), LeapSorting.CUSTOM, listOf("bob", "alice"))

        assertEquals(listOf("Bob", "Alice", "Carol"), real(sorted))
        assertPadded(sorted)
    }

    @Test
    fun `NONE sorting keeps the parsed order`() {
        val tank = player("zed", DungeonClass.TANK)
        val archer = player("alice", DungeonClass.ARCHER)

        val sorted = LeapSorter.sort(listOf(tank, archer), LeapSorting.NONE, emptyList())

        assertEquals(listOf("zed", "alice"), real(sorted))
        assertPadded(sorted)
    }

    // ------------------------------------------------------------- template

    @Test
    fun `the default template renders the player name`() {
        assertEquals("Leaped to ParityTester", LeapTemplate.render("Leaped to {name}", "ParityTester"))
    }

    @Test
    fun `every name placeholder is replaced`() {
        assertEquals("[ParityTester] Leaped to ParityTester", LeapTemplate.render("[{name}] Leaped to {name}", "ParityTester"))
    }

    @Test
    fun `other brace tokens stay literal`() {
        assertEquals("Leaped to ParityTester {0}", LeapTemplate.render("Leaped to {name} {0}", "ParityTester"))
        assertEquals("Leaped to ParityTester {}", LeapTemplate.render("Leaped to {name} {}", "ParityTester"))
    }

    @Test
    fun `a template is valid only when it contains the literal name placeholder`() {
        assertTrue(LeapTemplate.validate("Leaped to {name}"))
        assertTrue(LeapTemplate.validate("{name}"))
        assertTrue(LeapTemplate.validate("Leaped to {name} {0}"))
        assertFalse(LeapTemplate.validate("Leaped to someone"))
        assertFalse(LeapTemplate.validate("{NAME}"))
        assertFalse(LeapTemplate.validate("{name"))
        assertFalse(LeapTemplate.validate(""))
    }

    @Test
    fun `a template without a placeholder is rendered unchanged`() {
        assertEquals("Leaped to someone", LeapTemplate.render("Leaped to someone", "ParityTester"))
    }
}
