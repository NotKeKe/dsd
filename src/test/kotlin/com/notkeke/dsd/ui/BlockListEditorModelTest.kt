package com.notkeke.dsd.ui

import com.notkeke.dsd.core.config.BlockConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The block-list editor is the pure half of `BlockListScreen`; every rule here is enforced before a
 * value can reach the persisted config.
 */
class BlockListEditorModelTest {

    private val config = BlockConfig()
    private val model = BlockListEditorModel(config) { "2026-11-25T12:00:00Z" }

    @Test
    fun `adding a valid name stores it lower-case with the default reason`() {
        val result = model.add("  Steve  ", "")

        assertInstanceOf(BlockEditResult.Added::class.java, result)
        assertEquals(1, config.entries.size)
        val entry = config.entries.single()
        assertEquals("steve", entry.name)
        assertEquals(BlockListEditorModel.DEFAULT_REASON, entry.reason)
        assertEquals("2026-11-25T12:00:00Z", entry.addedAt)
        assertEquals("", entry.uuid)
    }

    @Test
    fun `an explicit reason is trimmed and kept`() {
        model.add("steve", "  Team killing  ")
        assertEquals("Team killing", config.entries.single().reason)
    }

    @Test
    fun `names shorter than three or longer than sixteen characters are rejected`() {
        assertEquals(
            BlockEditResult.InvalidName,
            model.add("ab", ""),
        )
        assertEquals(
            BlockEditResult.InvalidName,
            model.add("a".repeat(17), ""),
        )
        assertTrue(config.entries.isEmpty())
    }

    @Test
    fun `names with characters minecraft does not allow are rejected`() {
        assertEquals(BlockEditResult.InvalidName, model.add("bad name", ""))
        assertEquals(BlockEditResult.InvalidName, model.add("steve!", ""))
        assertTrue(config.entries.isEmpty())
    }

    @Test
    fun `duplicates are detected case-insensitively`() {
        model.add("Steve", "")
        assertEquals(BlockEditResult.Duplicate, model.add("steve", ""))
        assertEquals(BlockEditResult.Duplicate, model.add("  STEVE ", ""))
        assertEquals(1, config.entries.size)
    }

    @Test
    fun `entries keep insertion order`() {
        model.add("steve", "")
        model.add("alex", "")
        model.add("notch", "")
        assertEquals(listOf("steve", "alex", "notch"), model.entries.map { it.name })
    }

    @Test
    fun `removing an entry reports whether the index existed`() {
        model.add("steve", "")
        assertTrue(model.remove(0))
        assertTrue(config.entries.isEmpty())
        assertFalse(model.remove(0))
        assertFalse(model.remove(-1))
    }

    @Test
    fun `editing a reason trims it and falls back to the default when blank`() {
        model.add("steve", "old")
        assertTrue(model.updateReason(0, "  new reason  "))
        assertEquals("new reason", config.entries.single().reason)

        assertTrue(model.updateReason(0, "   "))
        assertEquals(BlockListEditorModel.DEFAULT_REASON, config.entries.single().reason)
    }

    @Test
    fun `editing a reason at an invalid index changes nothing`() {
        assertFalse(model.updateReason(3, "nope"))
        assertTrue(config.entries.isEmpty())
    }

    @Test
    fun `the entries view reflects the live config list`() {
        config.entries.add(com.notkeke.dsd.core.config.BlockEntry(name = "external"))
        assertEquals(listOf("external"), model.entries.map { it.name })
    }
}
