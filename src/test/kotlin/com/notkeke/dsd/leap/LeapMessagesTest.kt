package com.notkeke.dsd.leap

import com.notkeke.dsd.core.text.TextColor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * User-facing leap strings, pinned by `docs/spec/leap.md` §3.
 *
 * DSD prefixes its own chat output with `DSD> ` so it is distinguishable from Hypixel's messages.
 */
class LeapMessagesTest {

    @Test
    fun `the dead-player notice matches the spec wording`() {
        assertEquals("DSD> This player is dead, can't leap.", LeapMessages.deadPlayer().plain)
    }

    @Test
    fun `the dead-player notice is red`() {
        val text = LeapMessages.deadPlayer().spans.last()

        assertEquals(TextColor.RED, text.style.color)
    }
}
