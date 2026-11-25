package com.notkeke.dsd.parity

import com.notkeke.dsd.autofill.AutofillPlanner
import com.notkeke.dsd.autofill.TriggerMatcher
import com.notkeke.dsd.block.BlockList
import com.notkeke.dsd.block.KickLine
import com.notkeke.dsd.core.config.AutofillRule
import com.notkeke.dsd.core.config.BlockEntry
import com.notkeke.dsd.core.config.MatchMode
import com.notkeke.dsd.autofill.Refill
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

/**
 * Golden parity tests for AutoFill matching/refill and the block list
 * (`docs/spec/autofill-block.md`, `docs/spec/data-types.md`).
 */
class AutofillBlockParityTest {

    private fun rule(
        itemId: String = "ENDER_PEARL",
        target: Int = 16,
        trigger: String = "Starting in 3 seconds.",
        enabled: Boolean = true,
    ) = AutofillRule(itemId = itemId, targetCount = target, trigger = trigger, enabled = enabled)

    // ------------------------------------------------------------ triggers

    @Test
    fun `EXACT matches the whole chat text after trimming`() {
        val rule = rule()

        assertTrue(TriggerMatcher.matches(rule, "Starting in 3 seconds.", MatchMode.EXACT))
        assertTrue(TriggerMatcher.matches(rule, "  Starting in 3 seconds.  ", MatchMode.EXACT))
    }

    @Test
    fun `EXACT is case sensitive and rejects extra text`() {
        val rule = rule()

        assertFalse(TriggerMatcher.matches(rule, "starting in 3 seconds.", MatchMode.EXACT))
        assertFalse(TriggerMatcher.matches(rule, "Party > Starting in 3 seconds.", MatchMode.EXACT))
        assertFalse(TriggerMatcher.matches(rule, "Starting in 3 seconds. Go!", MatchMode.EXACT))
    }

    @Test
    fun `CONTAINS matches the trigger anywhere in the line`() {
        val rule = rule()

        assertTrue(TriggerMatcher.matches(rule, "Party > [MVP+] Steve: Starting in 3 seconds. Gl!", MatchMode.CONTAINS))
        assertTrue(TriggerMatcher.matches(rule, "Starting in 3 seconds.", MatchMode.CONTAINS))
    }

    @Test
    fun `CONTAINS is still case sensitive and needs the exact text`() {
        val rule = rule()

        assertFalse(TriggerMatcher.matches(rule, "Party > starting in 3 seconds.", MatchMode.CONTAINS))
        assertFalse(TriggerMatcher.matches(rule, "Starting in 4 seconds.", MatchMode.CONTAINS))
    }

    @Test
    fun `matching has no wildcards or regex`() {
        val rule = rule(trigger = "Starting in . seconds.")

        assertFalse(TriggerMatcher.matches(rule, "Starting in 3 seconds.", MatchMode.EXACT))
        assertFalse(TriggerMatcher.matches(rule, "Starting in 3 seconds.", MatchMode.CONTAINS))
    }

    @Test
    fun `a blank trigger never matches`() {
        // Rules must have a non-empty trigger; an empty one must not behave like "match everything".
        assertFalse(TriggerMatcher.matches(rule(trigger = ""), "Starting in 3 seconds.", MatchMode.EXACT))
        assertFalse(TriggerMatcher.matches(rule(trigger = ""), "", MatchMode.EXACT))
    }

    // -------------------------------------------------------------- refill

    @Test
    fun `only rules below target fire, in insertion order`() {
        val rules = listOf(
            rule(itemId = "ENDER_PEARL", target = 16),
            rule(itemId = "SUPERBOOM_TNT", target = 64),
            rule(itemId = "GRAPPLING_HOOK", target = 1, enabled = false),
        )
        val counts = mapOf("ENDER_PEARL" to 10, "SUPERBOOM_TNT" to 64, "GRAPPLING_HOOK" to 0)

        assertEquals(
            listOf(Refill(itemId = "ENDER_PEARL", current = 10, target = 16, need = 6)),
            AutofillPlanner.plan(rules, counts),
        )
    }

    @Test
    fun `multiple rules can fire for one message`() {
        val rules = listOf(
            rule(itemId = "ENDER_PEARL", target = 16),
            rule(itemId = "SUPERBOOM_TNT", target = 64),
        )
        val counts = mapOf("ENDER_PEARL" to 0, "SUPERBOOM_TNT" to 63)

        assertEquals(
            listOf(
                Refill(itemId = "ENDER_PEARL", current = 0, target = 16, need = 16),
                Refill(itemId = "SUPERBOOM_TNT", current = 63, target = 64, need = 1),
            ),
            AutofillPlanner.plan(rules, counts),
        )
    }

    @Test
    fun `an item missing from the inventory counts as zero`() {
        assertEquals(
            listOf(Refill(itemId = "ENDER_PEARL", current = 0, target = 16, need = 16)),
            AutofillPlanner.plan(listOf(rule()), emptyMap()),
        )
    }

    @Test
    fun `satisfied and disabled rules never fire`() {
        val rules = listOf(
            rule(itemId = "ENDER_PEARL", target = 16),
            rule(itemId = "SUPERBOOM_TNT", target = 64),
            rule(itemId = "GRAPPLING_HOOK", target = 1, enabled = false),
        )
        val counts = mapOf("ENDER_PEARL" to 16, "SUPERBOOM_TNT" to 64, "GRAPPLING_HOOK" to 0)

        assertTrue(AutofillPlanner.plan(rules, counts).isEmpty())
    }

    @Test
    fun `an inventory above target never fires`() {
        val counts = mapOf("ENDER_PEARL" to 64)

        assertTrue(AutofillPlanner.plan(listOf(rule()), counts).isEmpty())
    }

    // ------------------------------------------------------------ block list

    private fun entry(uuid: String, name: String, reason: String = "") =
        BlockEntry(uuid = uuid, name = name, reason = reason, addedAt = "2026-11-25T10:32:09Z")

    @Test
    fun `add stores the documented fields with a lower-case name`() {
        val list = BlockList(mutableListOf())

        list.add("3f2a1c0b9d8e4f7a6b5c4d3e2f1a0b9c", "ParityTester", "cheating", "2026-11-25T10:32:09Z")

        val stored = list.entries.single()
        assertEquals("3f2a1c0b9d8e4f7a6b5c4d3e2f1a0b9c", stored.uuid)
        assertEquals("paritytester", stored.name, "names are stored lower-case")
        assertEquals("cheating", stored.reason)
        assertEquals("2026-11-25T10:32:09Z", stored.addedAt)
    }

    @Test
    fun `add is an upsert by uuid`() {
        val list = BlockList(mutableListOf())
        list.add("uuid-1", "ParityTester", "first reason", "2026-11-25T10:00:00Z")

        list.add("uuid-1", "ParityTester", "second reason", "2026-11-25T11:00:00Z")

        assertEquals(1, list.entries.size)
        assertEquals("second reason", list.entries.single().reason)
        assertEquals("2026-11-25T11:00:00Z", list.entries.single().addedAt)
    }

    @Test
    fun `entries keep insertion order and an upsert does not move a row`() {
        val list = BlockList(mutableListOf())
        list.add("uuid-a", "Alice", "", "2026-11-25T10:00:00Z")
        list.add("uuid-b", "Bob", "", "2026-11-25T10:01:00Z")
        list.add("uuid-c", "Carol", "", "2026-11-25T10:02:00Z")

        list.add("uuid-b", "Bob", "updated", "2026-11-25T10:03:00Z")

        assertEquals(listOf("alice", "bob", "carol"), list.entries.map { it.name })
    }

    @Test
    fun `find works by name and by uuid`() {
        val list = BlockList(mutableListOf())
        list.add("uuid-1", "ParityTester", "cheating", "2026-11-25T10:00:00Z")

        assertEquals("uuid-1", list.find(byName = "paritytester")?.uuid)
        assertEquals("uuid-1", list.find(byName = "ParityTester")?.uuid, "lookup is case insensitive")
        assertEquals("paritytester", list.find(byUuid = "uuid-1")?.name)
        assertNull(list.find(byName = "someoneelse"))
        assertNull(list.find(byUuid = "uuid-unknown"))
    }

    @Test
    fun `remove accepts a name or a uuid and reports whether it removed anything`() {
        val list = BlockList(mutableListOf())
        list.add("uuid-1", "ParityTester", "", "2026-11-25T10:00:00Z")

        assertTrue(list.remove("paritytester"), "a name (any case) removes the entry")
        assertTrue(list.entries.isEmpty())

        list.add("uuid-2", "ParityTester", "", "2026-11-25T10:00:00Z")
        assertTrue(list.remove("uuid-2"), "a uuid removes the entry")
        assertTrue(list.entries.isEmpty())

        assertFalse(list.remove("nobody"))
    }

    @Test
    fun `the constructor exposes the stored entries in order`() {
        val list = BlockList(mutableListOf(entry("uuid-a", "alice"), entry("uuid-b", "bob")))

        assertEquals(listOf("alice", "bob"), list.entries.map { it.name })
    }

    // ------------------------------------------------------------- kick line

    @Test
    fun `the kick line uses the stored reason and the documented timestamp`() {
        assertEquals(
            """Kicking ParityTester, reason: "cheating" (added at 2026-11-25 10:32 UTC+0000)""",
            KickLine.text(
                name = "ParityTester",
                reason = "cheating",
                informReason = true,
                addedAt = Instant.parse("2026-11-25T10:32:09Z"),
            ),
        )
    }

    @Test
    fun `an empty or hidden reason falls back to the default wording`() {
        val addedAt = Instant.parse("2026-11-25T10:32:09Z")
        val expected = """Kicking ParityTester, reason: "You are on the block list" (added at 2026-11-25 10:32 UTC+0000)"""

        assertEquals(expected, KickLine.text("ParityTester", "", true, addedAt))
        assertEquals(expected, KickLine.text("ParityTester", null, true, addedAt))
        assertEquals(expected, KickLine.text("ParityTester", "cheating", false, addedAt))
    }

    @Test
    fun `the kick line keeps the joiner's display name`() {
        val line = KickLine.text("ParityTester", "cheating", true, Instant.parse("2026-11-25T10:32:09Z"))

        assertTrue(line.startsWith("Kicking ParityTester, reason: "), "display name, not the stored lower-case one: $line")
    }
}
