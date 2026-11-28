package com.notkeke.dsd.leap

import com.notkeke.dsd.core.config.LeapSorting
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.EnumSource

/**
 * Leap-menu ordering, from `docs/spec/leap.md` §2.
 *
 * Every mode returns exactly four slots (the menu has four quadrants), padded with
 * [DungeonPlayer.EMPTY]; the ODIN mode is the class-quadrant algorithm inherited from Odin, which
 * visits classes in ascending priority (BERSERK, TANK, then ARCHER/HEALER/MAGE), so TANK keeps the
 * contested quadrant 3 and MAGE is the one that spills. The DSD mode is ODIN with BERSERK and MAGE
 * swapped when the local player is an archer, so a standard party reads BERSERK, MAGE, HEALER, TANK.
 */
class LeapSorterTest {

    private fun player(name: String, clazz: DungeonClass, level: Int = 30, dead: Boolean = false) =
        DungeonPlayer(name, clazz, level, dead)

    @Test
    fun `ODIN puts every class in its default quadrant`() {
        val players = listOf(
            player("Bob", DungeonClass.BERSERK),
            player("Eve", DungeonClass.HEALER),
            player("Dan", DungeonClass.MAGE),
            player("Abe", DungeonClass.ARCHER),
        )

        val sorted = LeapSorter.sort(players, LeapSorting.ODIN, emptyList())

        assertEquals(
            listOf(
                player("Abe", DungeonClass.ARCHER),
                player("Bob", DungeonClass.BERSERK),
                player("Eve", DungeonClass.HEALER),
                player("Dan", DungeonClass.MAGE),
            ),
            sorted,
        )
    }

    @Test
    fun `ODIN gives a crowded quadrant's loser the first free quadrant`() {
        // MAGE and TANK both default to quadrant 3; TANK has the higher priority and keeps it,
        // so MAGE spills to the first free quadrant (0).
        val players = listOf(
            player("Dan", DungeonClass.MAGE),
            player("Eve", DungeonClass.HEALER),
            player("Cid", DungeonClass.TANK),
        )

        val sorted = LeapSorter.sort(players, LeapSorting.ODIN, emptyList())

        assertEquals(
            listOf(
                player("Dan", DungeonClass.MAGE),
                DungeonPlayer.EMPTY,
                player("Eve", DungeonClass.HEALER),
                player("Cid", DungeonClass.TANK),
            ),
            sorted,
        )
    }

    @Test
    fun `ODIN gives quadrant 3 to TANK and spills MAGE to the second round`() {
        val players = listOf(
            player("Abe", DungeonClass.ARCHER),
            player("Dan", DungeonClass.MAGE),
            player("Cid", DungeonClass.TANK),
        )

        val sorted = LeapSorter.sort(players, LeapSorting.ODIN, emptyList())

        assertEquals(
            listOf(
                player("Abe", DungeonClass.ARCHER),
                player("Dan", DungeonClass.MAGE),
                DungeonPlayer.EMPTY,
                player("Cid", DungeonClass.TANK),
            ),
            sorted,
        )
    }

    @Test
    fun `ODIN drops MAGE not TANK when five players compete`() {
        val players = listOf(
            player("Abe", DungeonClass.ARCHER),
            player("Dan", DungeonClass.MAGE),
            player("Cid", DungeonClass.TANK),
            player("Eve", DungeonClass.HEALER),
            player("Bob", DungeonClass.BERSERK),
        )

        val sorted = LeapSorter.sort(players, LeapSorting.ODIN, emptyList())

        assertEquals(
            listOf(
                player("Abe", DungeonClass.ARCHER),
                player("Bob", DungeonClass.BERSERK),
                player("Eve", DungeonClass.HEALER),
                player("Cid", DungeonClass.TANK),
            ),
            sorted,
        )
    }

    @Test
    fun `ODIN keeps a dead player in their class quadrant`() {
        val players = listOf(
            player("Abe", DungeonClass.ARCHER),
            player("Bob", DungeonClass.BERSERK),
            player("Eve", DungeonClass.HEALER),
            player("Dan", DungeonClass.MAGE, dead = true),
        )

        val sorted = LeapSorter.sort(players, LeapSorting.ODIN, emptyList())

        assertEquals(
            listOf(
                player("Abe", DungeonClass.ARCHER),
                player("Bob", DungeonClass.BERSERK),
                player("Eve", DungeonClass.HEALER),
                player("Dan", DungeonClass.MAGE, dead = true),
            ),
            sorted,
        )
    }

    @Test
    fun `ODIN pads a solo player`() {
        val sorted = LeapSorter.sort(listOf(player("Abe", DungeonClass.ARCHER)), LeapSorting.ODIN, emptyList())

        assertEquals(listOf(player("Abe", DungeonClass.ARCHER), DungeonPlayer.EMPTY, DungeonPlayer.EMPTY, DungeonPlayer.EMPTY), sorted)
    }

    @Test
    fun `ODIN drops the players that do not fit`() {
        val players = (1..5).map { player("P$it", DungeonClass.ARCHER) }

        val sorted = LeapSorter.sort(players, LeapSorting.ODIN, emptyList())

        assertEquals(4, sorted.size)
    }

    @Test
    fun `DSD sorting swaps berserker and mage when the local player is an archer`() {
        val players = listOf(
            player("Bob", DungeonClass.BERSERK),
            player("Dan", DungeonClass.MAGE),
            player("Eve", DungeonClass.HEALER),
            player("Cid", DungeonClass.TANK),
        )

        val sorted = LeapSorter.sort(players, LeapSorting.DSD, emptyList(), DungeonClass.ARCHER)

        assertEquals(
            listOf(
                player("Bob", DungeonClass.BERSERK),
                player("Dan", DungeonClass.MAGE),
                player("Eve", DungeonClass.HEALER),
                player("Cid", DungeonClass.TANK),
            ),
            sorted,
        )
        // The documented contrast: ODIN keeps MAGE's default quadrant 3 contested with TANK and
        // spills MAGE into the first free quadrant (0), so the same party reads MAGE, BERSERK, HEALER, TANK.
        assertEquals(
            listOf(
                player("Dan", DungeonClass.MAGE),
                player("Bob", DungeonClass.BERSERK),
                player("Eve", DungeonClass.HEALER),
                player("Cid", DungeonClass.TANK),
            ),
            LeapSorter.sort(players, LeapSorting.ODIN, emptyList(), DungeonClass.ARCHER),
        )
    }

    @Test
    fun `DSD sorting matches ODIN for every other local class`() {
        val players = listOf(
            player("Bob", DungeonClass.BERSERK),
            player("Dan", DungeonClass.MAGE),
            player("Eve", DungeonClass.HEALER),
            player("Cid", DungeonClass.TANK),
        )
        val odin = LeapSorter.sort(players, LeapSorting.ODIN, emptyList())

        for (selfClass in listOf(DungeonClass.BERSERK, DungeonClass.HEALER, DungeonClass.MAGE, DungeonClass.TANK, null)) {
            assertEquals(
                odin,
                LeapSorter.sort(players, LeapSorting.DSD, emptyList(), selfClass),
                "DSD must equal ODIN when the local class is $selfClass",
            )
        }
    }

    @Test
    fun `DSD sorting keeps mage right of berserker without a tank`() {
        val players = listOf(
            player("Bob", DungeonClass.BERSERK),
            player("Dan", DungeonClass.MAGE),
            player("Eve", DungeonClass.HEALER),
        )

        val sorted = LeapSorter.sort(players, LeapSorting.DSD, emptyList(), DungeonClass.ARCHER)

        assertEquals(
            listOf(
                player("Bob", DungeonClass.BERSERK),
                player("Dan", DungeonClass.MAGE),
                player("Eve", DungeonClass.HEALER),
                DungeonPlayer.EMPTY,
            ),
            sorted,
        )
    }

    @Test
    fun `CLASS orders by class then name`() {
        val players = listOf(
            player("Dan", DungeonClass.MAGE),
            player("Zed", DungeonClass.ARCHER),
            player("Abe", DungeonClass.ARCHER),
        )

        val sorted = LeapSorter.sort(players, LeapSorting.CLASS, emptyList())

        assertEquals(
            listOf(
                player("Abe", DungeonClass.ARCHER),
                player("Zed", DungeonClass.ARCHER),
                player("Dan", DungeonClass.MAGE),
                DungeonPlayer.EMPTY,
            ),
            sorted,
        )
    }

    @Test
    fun `NAME orders alphabetically`() {
        val players = listOf(player("Zed", DungeonClass.ARCHER), player("Abe", DungeonClass.MAGE))

        val sorted = LeapSorter.sort(players, LeapSorting.NAME, emptyList())

        assertEquals(
            listOf(player("Abe", DungeonClass.MAGE), player("Zed", DungeonClass.ARCHER), DungeonPlayer.EMPTY, DungeonPlayer.EMPTY),
            sorted,
        )
    }

    @Test
    fun `CUSTOM follows the configured order and puts unknown names last`() {
        val players = listOf(
            player("Abe", DungeonClass.ARCHER),
            player("Zed", DungeonClass.MAGE),
            player("Cid", DungeonClass.TANK),
        )

        val sorted = LeapSorter.sort(players, LeapSorting.CUSTOM, listOf("zed", "abe"))

        assertEquals(
            listOf(player("Zed", DungeonClass.MAGE), player("Abe", DungeonClass.ARCHER), player("Cid", DungeonClass.TANK), DungeonPlayer.EMPTY),
            sorted,
        )
    }

    @Test
    fun `NONE keeps the parsed order`() {
        val players = listOf(player("Dan", DungeonClass.MAGE), player("Abe", DungeonClass.ARCHER))

        val sorted = LeapSorter.sort(players, LeapSorting.NONE, emptyList())

        assertEquals(
            listOf(player("Dan", DungeonClass.MAGE), player("Abe", DungeonClass.ARCHER), DungeonPlayer.EMPTY, DungeonPlayer.EMPTY),
            sorted,
        )
    }

    @ParameterizedTest
    @EnumSource(LeapSorting::class)
    fun `every mode returns exactly four slots`(mode: LeapSorting) {
        assertEquals(4, LeapSorter.sort(emptyList(), mode, emptyList()).size)
        assertEquals(4, LeapSorter.sort((1..7).map { player("P$it", DungeonClass.MAGE) }, mode, emptyList()).size)
    }
}
