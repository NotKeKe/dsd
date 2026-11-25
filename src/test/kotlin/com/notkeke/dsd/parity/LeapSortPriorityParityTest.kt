package com.notkeke.dsd.parity

import com.notkeke.dsd.core.config.LeapSorting
import com.notkeke.dsd.leap.DungeonClass
import com.notkeke.dsd.leap.DungeonPlayer
import com.notkeke.dsd.leap.LeapSorter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * HELD BACK — spec/implementation disagreement, reported to the lead on 2026-11-25.
 *
 * `docs/spec/leap.md` §2 (Sorting) says ODIN mode places players
 * "ARCHER→0, BERSERK→1, HEALER→2, MAGE→3, TANK→3 **in ascending class priority**; players whose
 * quadrant is taken go to a second round and fill the remaining empty quadrants in order."
 *
 * Ascending `DungeonClass` order is ARCHER, BERSERK, HEALER, MAGE, TANK, so MAGE is placed before
 * TANK: with one mage and one tank, MAGE keeps quadrant 3 and TANK is displaced to quadrant 1; with
 * all five classes, MAGE keeps quadrant 3 and TANK is dropped.
 *
 * The current `leap/LeapSorter.kt` does the opposite (TANK keeps 3, MAGE is displaced/dropped), so
 * these two tests fail against `feat/leap` tip 4ead534. They are kept out of the compiled test set
 * until the lead either fixes the sorter or amends leap.md to pin TANK-before-MAGE priority —
 * activation is a plain `git mv LeapSortPriorityParityTest.kt.pending LeapSortPriorityParityTest.kt`.
 */
class LeapSortPriorityParityTest {

    private fun player(name: String, clazz: DungeonClass) =
        DungeonPlayer(name, clazz, 30, isDead = false)

    @Test
    fun `ODIN sorting uses the documented default quadrants`() {
        val archer = player("Archer", DungeonClass.ARCHER)
        val mage = player("Mage", DungeonClass.MAGE)
        val tank = player("Tank", DungeonClass.TANK)

        val sorted = LeapSorter.sort(listOf(archer, mage, tank), LeapSorting.ODIN, emptyList())

        // ARCHER->0, MAGE->3, TANK shares 3 and is displaced to the first free quadrant (1).
        assertEquals(
            listOf("Archer", "Tank", null, "Mage"),
            sorted.map { if (it.clazz == DungeonClass.EMPTY) null else it.name },
        )
    }

    @Test
    fun `ODIN sorting drops the fifth player because only four quadrants exist`() {
        val players = listOf(
            player("Archer", DungeonClass.ARCHER),
            player("Berserk", DungeonClass.BERSERK),
            player("Healer", DungeonClass.HEALER),
            player("Mage", DungeonClass.MAGE),
            player("Tank", DungeonClass.TANK),
        )

        val sorted = LeapSorter.sort(players, LeapSorting.ODIN, emptyList())

        // Ascending class priority fills 0,1,2,3 with ARCHER..MAGE; TANK has no quadrant left.
        assertEquals(listOf("Archer", "Berserk", "Healer", "Mage"), sorted.filter { it.clazz != DungeonClass.EMPTY }.map { it.name })
    }
}
