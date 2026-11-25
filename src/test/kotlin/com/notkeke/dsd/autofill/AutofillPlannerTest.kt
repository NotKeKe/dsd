package com.notkeke.dsd.autofill

import com.notkeke.dsd.core.config.AutofillRule
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class AutofillPlannerTest {

    private fun rule(itemId: String, target: Int, enabled: Boolean = true) =
        AutofillRule(itemId = itemId, targetCount = target, trigger = "go", enabled = enabled)

    @Test
    fun `plans a refill with the missing amount`() {
        val refills = AutofillPlanner.plan(listOf(rule("ENDER_PEARL", 16)), mapOf("ENDER_PEARL" to 3))

        assertEquals(listOf(Refill("ENDER_PEARL", current = 3, target = 16, need = 13)), refills)
    }

    @Test
    fun `a missing item counts as zero`() {
        val refills = AutofillPlanner.plan(listOf(rule("ENDER_PEARL", 16)), emptyMap())

        assertEquals(listOf(Refill("ENDER_PEARL", current = 0, target = 16, need = 16)), refills)
    }

    @Test
    fun `satisfied and over-target stacks produce nothing`() {
        val rules = listOf(rule("ENDER_PEARL", 16))

        assertTrue(AutofillPlanner.plan(rules, mapOf("ENDER_PEARL" to 16)).isEmpty())
        assertTrue(AutofillPlanner.plan(rules, mapOf("ENDER_PEARL" to 64)).isEmpty())
    }

    @Test
    fun `disabled rules are skipped`() {
        val rules = listOf(rule("ENDER_PEARL", 16, enabled = false))

        assertTrue(AutofillPlanner.plan(rules, mapOf("ENDER_PEARL" to 0)).isEmpty())
    }

    @Test
    fun `rule order is preserved and several rules may fire together`() {
        val rules = listOf(
            rule("ENDER_PEARL", 16),
            rule("GOLDEN_APPLE", 8),
            rule("ENDER_PEARL", 32),
            rule("ARROW", 64, enabled = false),
        )
        val counts = mapOf("ENDER_PEARL" to 4, "GOLDEN_APPLE" to 8, "ARROW" to 0)

        assertEquals(
            listOf(
                Refill("ENDER_PEARL", current = 4, target = 16, need = 12),
                Refill("ENDER_PEARL", current = 4, target = 32, need = 28),
            ),
            AutofillPlanner.plan(rules, counts),
        )
    }

    @Test
    fun `invalid targets are ignored defensively`() {
        assertTrue(AutofillPlanner.plan(listOf(rule("ENDER_PEARL", 0)), emptyMap()).isEmpty())
        assertTrue(AutofillPlanner.plan(listOf(rule("ENDER_PEARL", -5)), emptyMap()).isEmpty())
    }

    @Test
    fun `rule ids are normalised before counting and sending`() {
        val rules = listOf(rule("ender_pearl", 16), rule("skyblock:GOLDEN_APPLE", 8))
        val counts = mapOf("ENDER_PEARL" to 3, "GOLDEN_APPLE" to 2)

        assertEquals(
            listOf(
                Refill("ENDER_PEARL", current = 3, target = 16, need = 13),
                Refill("GOLDEN_APPLE", current = 2, target = 8, need = 6),
            ),
            AutofillPlanner.plan(rules, counts),
        )
    }

    @Test
    fun `a rule whose normalised id is empty is ignored`() {
        assertTrue(AutofillPlanner.plan(listOf(rule("  ", 16), rule("skyblock:", 16)), emptyMap()).isEmpty())
    }
}
