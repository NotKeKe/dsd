package com.notkeke.dsd.ui

import com.notkeke.dsd.core.config.AutofillConfig
import com.notkeke.dsd.core.config.AutofillRule
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The auto-fill editor validates every field before touching the persisted rule list, and keeps the
 * DSD ordering rule: rules are stored in insertion order.
 */
class AutofillEditorModelTest {

    private val config = AutofillConfig()
    private val model = AutofillEditorModel(config)

    @Test
    fun `a valid rule is normalised and appended`() {
        val result = model.add("  ender_pearl ", " 16 ", "  Starting in 3 seconds.  ")

        assertInstanceOf(AutofillEditResult.Added::class.java, result)
        val rule = config.rules.single()
        assertEquals("ENDER_PEARL", rule.itemId)
        assertEquals(16, rule.targetCount)
        assertEquals("Starting in 3 seconds.", rule.trigger)
        assertTrue(rule.enabled)
    }

    @Test
    fun `rules keep insertion order`() {
        model.add("ENDER_PEARL", "16", "a")
        model.add("SPIRIT_LEAP", "1", "b")
        model.add("SUPERBOOM_TNT", "64", "c")
        assertEquals(listOf("ENDER_PEARL", "SPIRIT_LEAP", "SUPERBOOM_TNT"), config.rules.map { it.itemId })
    }

    @Test
    fun `an empty item id is rejected`() {
        val result = model.add("   ", "1", "trigger")
        assertEquals(
            mapOf(AutofillField.ITEM_ID to AutofillEditorModel.ERROR_ITEM_ID),
            (result as AutofillEditResult.Invalid).errors,
        )
        assertTrue(config.rules.isEmpty())
    }

    @Test
    fun `a target that is not a positive integer is rejected`() {
        for (target in listOf("", "0", "-3", "abc", "1.5")) {
            val result = model.add("ENDER_PEARL", target, "trigger")
            assertInstanceOf(AutofillEditResult.Invalid::class.java, result, "target '$target'")
            assertEquals(
                mapOf(AutofillField.TARGET to AutofillEditorModel.ERROR_TARGET),
                (result as AutofillEditResult.Invalid).errors,
            )
        }
        assertTrue(config.rules.isEmpty())
    }

    @Test
    fun `a blank trigger is rejected`() {
        val result = model.add("ENDER_PEARL", "1", "   ")
        assertEquals(
            mapOf(AutofillField.TRIGGER to AutofillEditorModel.ERROR_TRIGGER),
            (result as AutofillEditResult.Invalid).errors,
        )
        assertTrue(config.rules.isEmpty())
    }

    @Test
    fun `all invalid fields are reported at once`() {
        val result = model.add("", "0", "")
        assertEquals(
            setOf(AutofillField.ITEM_ID, AutofillField.TARGET, AutofillField.TRIGGER),
            (result as AutofillEditResult.Invalid).errors.keys,
        )
    }

    @Test
    fun `updating a rule replaces it in place and keeps its enabled state`() {
        model.add("ENDER_PEARL", "16", "old")
        model.toggle(0)
        assertFalse(config.rules.single().enabled)

        val result = model.update(0, " spirit_leap ", "2", "new")

        assertInstanceOf(AutofillEditResult.Updated::class.java, result)
        val rule = config.rules.single()
        assertEquals("SPIRIT_LEAP", rule.itemId)
        assertEquals(2, rule.targetCount)
        assertEquals("new", rule.trigger)
        assertFalse(rule.enabled)
    }

    @Test
    fun `an invalid update leaves the old rule untouched`() {
        model.add("ENDER_PEARL", "16", "old")
        val result = model.update(0, "", "0", "")
        assertInstanceOf(AutofillEditResult.Invalid::class.java, result)
        assertEquals(AutofillRule("ENDER_PEARL", 16, "old", true), config.rules.single())
    }

    @Test
    fun `toggling flips enabled and rejects unknown indexes`() {
        model.add("ENDER_PEARL", "16", "old")
        assertTrue(model.toggle(0))
        assertFalse(config.rules.single().enabled)
        assertTrue(model.toggle(0))
        assertTrue(config.rules.single().enabled)
        assertFalse(model.toggle(1))
    }

    @Test
    fun `removing keeps the remaining order and rejects unknown indexes`() {
        model.add("A", "1", "a")
        model.add("B", "1", "b")
        model.add("C", "1", "c")

        assertTrue(model.remove(1))
        assertEquals(listOf("A", "C"), config.rules.map { it.itemId })
        assertFalse(model.remove(5))
        assertFalse(model.remove(-1))
    }

    @Test
    fun `the rules view reflects the live config list`() {
        config.rules.add(AutofillRule("EXTERNAL", 1, "x", true))
        assertEquals(listOf("EXTERNAL"), model.rules.map { it.itemId })
    }
}
