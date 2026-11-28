package com.notkeke.dsd.leap

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Tab-list snapshot handling for the leap menu.
 *
 * A dead player's tab-list line replaces their class with `DEAD`, but `docs/spec/leap.md` §3 requires
 * that they keep their slot — so the roster remembers the class it saw before the death. This is the
 * same merge Odin performs against `previousTeammates`.
 *
 * The roster also keeps the local player's own class (`selfClass`): the local player is excluded from
 * `current()`, yet `docs/spec/leap.md` §2 needs their class to pass as `selfClass` to `LeapSorter.sort`.
 */
class TeammateRosterTest {

    private fun roster(localName: String? = "Me") = TeammateRoster { localName }

    @Test
    fun `parses the lines and excludes the local player`() {
        val roster = roster()

        val teammates = roster.update(
            listOf(
                "[30] Keke (Archer XL)",
                "[30] Me (Mage XXX)",
                "Area: The Catacombs (F7)",
            ),
        )

        assertEquals(listOf(DungeonPlayer("Keke", DungeonClass.ARCHER, 40, false)), teammates)
    }

    @Test
    fun `a dead player keeps the class and level seen before dying`() {
        val roster = roster()
        roster.update(listOf("[30] Keke (Archer XL)"))

        val teammates = roster.update(listOf("[30] Keke (DEAD)"))

        assertEquals(listOf(DungeonPlayer("Keke", DungeonClass.ARCHER, 40, true)), teammates)
    }

    @Test
    fun `a revived player gets their class back`() {
        val roster = roster()
        roster.update(listOf("[30] Keke (Archer XL)"))
        roster.update(listOf("[30] Keke (DEAD)"))
        roster.update(listOf("[30] Keke (Archer XLI)"))

        assertEquals(listOf(DungeonPlayer("Keke", DungeonClass.ARCHER, 41, false)), roster.current())
    }

    @Test
    fun `a first-sight death is kept with an unknown class`() {
        val roster = roster()

        val teammates = roster.update(listOf("[30] Keke (DEAD)"))

        assertEquals(listOf(DungeonPlayer("Keke", DungeonClass.EMPTY, -1, true)), teammates)
    }

    @Test
    fun `players missing from the new snapshot are dropped`() {
        val roster = roster()
        roster.update(listOf("[30] Keke (Archer XL)", "[30] Bob (Tank V)"))

        val teammates = roster.update(listOf("[30] Keke (Archer XL)"))

        assertEquals(listOf("Keke"), teammates.map { it.name })
    }

    @Test
    fun `a repeated line does not duplicate the player`() {
        val roster = roster()

        val teammates = roster.update(listOf("[30] Keke (Archer XL)", "[30] Keke (Archer XL)"))

        assertEquals(1, teammates.size)
    }

    @Test
    fun `the local name comparison is case insensitive`() {
        val roster = roster("keke")

        assertTrue(roster.update(listOf("[30] Keke (Archer XL)")).isEmpty())
    }

    @Test
    fun `everything is excluded while the local name is unknown`() {
        val roster = roster(null)

        assertEquals(1, roster.update(listOf("[30] Me (Archer XL)")).size)
    }

    @Test
    fun `clear forgets the snapshot`() {
        val roster = roster()
        roster.update(listOf("[30] Keke (Archer XL)"))

        roster.clear()

        assertTrue(roster.current().isEmpty())
    }

    @Test
    fun `the local player's class is remembered although they are not a teammate`() {
        val roster = roster("NotKeKe")

        roster.update(listOf("[30] NotKeKe (Archer XL)", "[30] Bob (Tank V)"))

        assertEquals(listOf(DungeonPlayer("Bob", DungeonClass.TANK, 5, false)), roster.current())
        assertEquals(DungeonClass.ARCHER, roster.selfClass())
    }

    @Test
    fun `a dead local player keeps the class they had`() {
        val roster = roster("NotKeKe")
        roster.update(listOf("[30] NotKeKe (Archer XL)"))

        roster.update(listOf("[30] NotKeKe (DEAD)"))

        assertEquals(DungeonClass.ARCHER, roster.selfClass())
    }

    @Test
    fun `selfClass is null before the local player line appears`() {
        val roster = roster("NotKeKe")
        roster.update(listOf("[30] Bob (Tank V)"))
        assertNull(roster.selfClass())

        roster.update(listOf("[30] NotKeKe (Archer XL)"))
        roster.clear()

        assertNull(roster.selfClass())
    }

    @Test
    fun `the roster keeps the parsed order`() {
        val roster = roster()

        val teammates = roster.update(listOf("[30] Bob (Tank V)", "[30] Keke (Archer XL)"))

        assertEquals(listOf("Bob", "Keke"), teammates.map { it.name })
    }
}
