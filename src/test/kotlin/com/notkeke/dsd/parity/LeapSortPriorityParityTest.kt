package com.notkeke.dsd.parity

import com.notkeke.dsd.core.config.LeapSorting
import com.notkeke.dsd.leap.DungeonClass
import com.notkeke.dsd.leap.DungeonPlayer
import com.notkeke.dsd.leap.LeapSorter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Odin-parity check for the contested quadrant 3 (`docs/spec/leap.md` §2).
 *
 * ODIN mode visits players in ascending class **priority** — `BERSERK 0`, `TANK 1`, `ARCHER 2`,
 * `HEALER 2`, `MAGE 2` (equal priorities keep the tab-list order) — and gives each one their class's
 * default quadrant (ARCHER→0, BERSERK→1, HEALER→2, MAGE→3, TANK→3) while it is still free. Everyone
 * else goes to a second round that fills the remaining empty quadrants in index order.
 *
 * So TANK (1) outranks MAGE (2): with one mage and one tank, TANK keeps quadrant 3 and MAGE is
 * displaced to the first free quadrant; with all five classes, TANK keeps quadrant 3 and MAGE is
 * dropped. `leap/LeapSorter.kt` must visit the players in that priority order — these two
 * assertions pin it.
 */
class LeapSortPriorityParityTest {

    private fun player(name: String, clazz: DungeonClass) =
        DungeonPlayer(name, clazz, 30, isDead = false)

    @Test
    fun `ODIN sorting gives the contested quadrant to TANK`() {
        val archer = player("Archer", DungeonClass.ARCHER)
        val mage = player("Mage", DungeonClass.MAGE)
        val tank = player("Tank", DungeonClass.TANK)

        val sorted = LeapSorter.sort(listOf(archer, mage, tank), LeapSorting.ODIN, emptyList())

        // ARCHER->0, TANK->3, MAGE shares 3 and is displaced to the first free quadrant (1).
        assertEquals(
            listOf("Archer", "Mage", null, "Tank"),
            sorted.map { if (it.clazz == DungeonClass.EMPTY) null else it.name },
        )
    }

    @Test
    fun `ODIN sorting drops MAGE because only four quadrants exist`() {
        val players = listOf(
            player("Archer", DungeonClass.ARCHER),
            player("Berserk", DungeonClass.BERSERK),
            player("Healer", DungeonClass.HEALER),
            player("Mage", DungeonClass.MAGE),
            player("Tank", DungeonClass.TANK),
        )

        val sorted = LeapSorter.sort(players, LeapSorting.ODIN, emptyList())

        // Ascending class priority fills 0,1,2,3 with ARCHER, BERSERK, HEALER, TANK; MAGE has no
        // quadrant left.
        assertEquals(listOf("Archer", "Berserk", "Healer", "Tank"), sorted.filter { it.clazz != DungeonClass.EMPTY }.map { it.name })
    }
}
