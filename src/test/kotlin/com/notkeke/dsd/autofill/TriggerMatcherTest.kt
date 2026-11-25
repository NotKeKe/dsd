package com.notkeke.dsd.autofill

import com.notkeke.dsd.core.config.AutofillRule
import com.notkeke.dsd.core.config.MatchMode
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class TriggerMatcherTest {

    private fun rule(trigger: String) =
        AutofillRule(itemId = "ENDER_PEARL", targetCount = 16, trigger = trigger)

    @Test
    fun `exact mode matches the whole message after trimming`() {
        val rule = rule("Starting in 3 seconds.")

        assertTrue(TriggerMatcher.matches(rule, "Starting in 3 seconds.", MatchMode.EXACT))
        assertTrue(TriggerMatcher.matches(rule, "  Starting in 3 seconds.  ", MatchMode.EXACT))
    }

    @Test
    fun `exact mode rejects a trigger embedded in a longer line`() {
        assertFalse(
            TriggerMatcher.matches(
                rule("Starting in 3 seconds."),
                "Party > Starting in 3 seconds.",
                MatchMode.EXACT,
            ),
        )
    }

    @Test
    fun `matching is case sensitive`() {
        assertFalse(
            TriggerMatcher.matches(rule("Starting in 3 seconds."), "starting in 3 seconds.", MatchMode.EXACT),
        )
        assertFalse(TriggerMatcher.matches(rule("Starting"), "starting now", MatchMode.CONTAINS))
    }

    @Test
    fun `contains mode matches the trigger anywhere in the line`() {
        val rule = rule("Starting in 3 seconds.")

        assertTrue(TriggerMatcher.matches(rule, "Party > Starting in 3 seconds. Good luck!", MatchMode.CONTAINS))
        assertTrue(TriggerMatcher.matches(rule, "Starting in 3 seconds.", MatchMode.CONTAINS))
        assertFalse(TriggerMatcher.matches(rule, "Starting in 5 seconds.", MatchMode.CONTAINS))
    }

    @Test
    fun `wildcards and regex are treated literally`() {
        assertFalse(TriggerMatcher.matches(rule("Starting.*"), "Starting now", MatchMode.CONTAINS))
        assertFalse(TriggerMatcher.matches(rule("Starting in \\(\\d\\)"), "Starting in 3", MatchMode.CONTAINS))
        assertTrue(TriggerMatcher.matches(rule("Starting.*"), "Starting.* now", MatchMode.CONTAINS))
    }

    @Test
    fun `a blank trigger never matches`() {
        assertFalse(TriggerMatcher.matches(rule(""), "anything", MatchMode.EXACT))
        assertFalse(TriggerMatcher.matches(rule("   "), "   ", MatchMode.EXACT))
        assertFalse(TriggerMatcher.matches(rule(""), "", MatchMode.CONTAINS))
    }
}
