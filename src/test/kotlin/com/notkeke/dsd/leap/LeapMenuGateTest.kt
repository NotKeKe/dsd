package com.notkeke.dsd.leap

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Menu takeover gate, from `docs/spec/leap.md` §3: the custom menu is active only while the open
 * screen title is `Spirit Leap` or `Teleport to Player`. Title matching is exact — no case folding,
 * no trimming — so the vanilla screens are the only ones taken over.
 */
class LeapMenuGateTest {

    @Test
    fun `only the two vanilla leap screen titles are leap titles`() {
        assertTrue(LeapMenuGate.isLeapTitle("Spirit Leap"))
        assertTrue(LeapMenuGate.isLeapTitle("Teleport to Player"))

        assertFalse(LeapMenuGate.isLeapTitle(null))
        assertFalse(LeapMenuGate.isLeapTitle("Chest"))
        assertFalse(LeapMenuGate.isLeapTitle("spirit leap"))
        assertFalse(LeapMenuGate.isLeapTitle("Spirit Leap "))
    }

    @Test
    fun `takes over only when a leap screen holds a real card`() {
        val keke = DungeonPlayer("Keke", DungeonClass.MAGE, 40, isDead = false)
        val deadKeke = DungeonPlayer("Keke", DungeonClass.MAGE, 40, isDead = true)
        val emptySlots = List(4) { DungeonPlayer.EMPTY }
        val liveSlots = List(4) { if (it == 0) keke else DungeonPlayer.EMPTY }
        val deadSlots = List(4) { if (it == 0) deadKeke else DungeonPlayer.EMPTY }

        assertTrue(LeapMenuGate.takesOver("Spirit Leap", liveSlots))

        assertFalse(LeapMenuGate.takesOver("Spirit Leap", emptySlots))
        assertFalse(LeapMenuGate.takesOver("Chest", liveSlots))
        assertFalse(LeapMenuGate.takesOver(null, liveSlots))

        assertTrue(LeapMenuGate.takesOver("Teleport to Player", deadSlots))
    }
}
