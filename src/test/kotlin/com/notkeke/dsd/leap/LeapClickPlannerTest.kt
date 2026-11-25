package com.notkeke.dsd.leap

import com.notkeke.dsd.support.FakeClock
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Click planning for the leap overlay, from `docs/spec/leap.md` §4.
 *
 * The Minecraft side only supplies what it sees (slot index + hover name) and performs what the plan
 * says, so the "which slot is this player" and "is this player dead / empty" decisions stay testable.
 */
class LeapClickPlannerTest {

    private fun slots(vararg entries: Pair<Int, String>) = entries.map { SlotName(it.first, it.second) }

    private val keke = DungeonPlayer("Keke", DungeonClass.MAGE, 40, false)
    private val deadKeke = DungeonPlayer("Keke", DungeonClass.MAGE, 40, true)

    @Test
    fun `finds the slot whose hover name ends with the player name`() {
        val container = slots(11 to "Teleport to Bob", 12 to "Teleport to Keke")

        assertEquals(12, LeapClickPlanner.slotFor(container, "Keke"))
    }

    @Test
    fun `matches a bare hover name`() {
        assertEquals(13, LeapClickPlanner.slotFor(slots(13 to "Keke"), "Keke"))
    }

    @Test
    fun `matching is case insensitive`() {
        assertEquals(11, LeapClickPlanner.slotFor(slots(11 to "teleport to keke"), "Keke"))
    }

    @Test
    fun `colour codes in the hover name are stripped before matching`() {
        assertEquals(11, LeapClickPlanner.slotFor(slots(11 to "\u00a7bTeleport to \u00a7dKeke"), "Keke"))
    }

    @Test
    fun `the first matching slot wins`() {
        val container = slots(11 to "Keke", 12 to "Keke")

        assertEquals(11, LeapClickPlanner.slotFor(container, "Keke"))
    }

    @Test
    fun `no matching slot yields null`() {
        assertNull(LeapClickPlanner.slotFor(slots(11 to "Teleport to Bob"), "Keke"))
        assertNull(LeapClickPlanner.slotFor(emptyList(), "Keke"))
        assertNull(LeapClickPlanner.slotFor(slots(11 to "Keke"), ""))
    }

    @Test
    fun `an empty card plans nothing`() {
        assertEquals(LeapAction.Ignore, LeapClickPlanner.plan(DungeonPlayer.EMPTY, slots(11 to "Keke"), LeapTemplate.DEFAULT, true))
    }

    @Test
    fun `a dead player is reported instead of clicked`() {
        assertEquals(LeapAction.Dead, LeapClickPlanner.plan(deadKeke, slots(11 to "Keke"), LeapTemplate.DEFAULT, true))
    }

    @Test
    fun `a live player plans the slot click and the rendered message`() {
        val action = LeapClickPlanner.plan(keke, slots(11 to "Teleport to Keke"), "Leaped to {name}", true)

        assertEquals(LeapAction.Leap(11, "Leaped to Keke"), action)
    }

    @Test
    fun `send-on-click disabled still clicks but sends nothing`() {
        val action = LeapClickPlanner.plan(keke, slots(11 to "Keke"), LeapTemplate.DEFAULT, false)

        assertEquals(LeapAction.Leap(11, null), action)
    }

    @Test
    fun `a player without a container slot is not clicked`() {
        assertEquals(LeapAction.Ignore, LeapClickPlanner.plan(keke, slots(11 to "Bob"), LeapTemplate.DEFAULT, true))
    }

    @Test
    fun `repeat activations of the same player are suppressed for 500 milliseconds`() {
        val clock = FakeClock()
        val gate = LeapClickGate(clock)

        assertTrue(gate.allow("Keke"))
        assertFalse(gate.allow("Keke"))

        clock.advance(499)
        assertFalse(gate.allow("Keke"))

        clock.advance(1)
        assertTrue(gate.allow("Keke"))
    }

    @Test
    fun `another player is not suppressed`() {
        val gate = LeapClickGate(FakeClock())

        assertTrue(gate.allow("Keke"))
        assertTrue(gate.allow("Bob"))
    }

    @Test
    fun `the suppression window can be reset`() {
        val gate = LeapClickGate(FakeClock())
        gate.allow("Keke")

        gate.reset()

        assertTrue(gate.allow("Keke"))
    }
}
