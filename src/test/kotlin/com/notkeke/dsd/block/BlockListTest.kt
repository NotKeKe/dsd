package com.notkeke.dsd.block

import com.notkeke.dsd.core.config.BlockEntry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class BlockListTest {

    private val backing = mutableListOf<BlockEntry>()
    private val list = BlockList(backing)

    @Test
    fun `add stores the name lower-case and keeps insertion order`() {
        list.add("uuid-1", "Steve", "cheating", "2026-11-25T10:32:09Z")
        list.add("uuid-2", "ALEX", "", "2026-11-25T10:33:00Z")

        assertEquals(listOf("steve", "alex"), list.entries.map { it.name })
        assertEquals(
            BlockEntry("uuid-1", "steve", "cheating", "2026-11-25T10:32:09Z"),
            list.entries.first(),
        )
    }

    @Test
    fun `mutations write into the provided list so the UI sees them`() {
        list.add("uuid-1", "steve", "", "")

        assertEquals(1, backing.size)
        assertSame(backing.first(), list.entries.first())

        list.remove("steve")
        assertTrue(backing.isEmpty())
    }

    @Test
    fun `add is an upsert by uuid and keeps the original position`() {
        list.add("uuid-1", "steve", "old", "2026-11-25T10:00:00Z")
        list.add("uuid-2", "alex", "", "")
        list.add("uuid-1", "Steve", "new reason", "2026-11-26T11:00:00Z")

        assertEquals(2, list.entries.size)
        assertEquals("uuid-1", list.entries[0].uuid)
        assertEquals("steve", list.entries[0].name)
        assertEquals("new reason", list.entries[0].reason)
        assertEquals("2026-11-26T11:00:00Z", list.entries[0].addedAt)
        assertEquals("alex", list.entries[1].name)
    }

    @Test
    fun `find by name is case-insensitive`() {
        list.add("uuid-1", "steve", "", "")

        assertEquals("uuid-1", list.find(byName = "Steve")?.uuid)
        assertEquals("uuid-1", list.find(byName = "  sTeVe ").let { it?.uuid })
        assertNull(list.find(byName = "alex"))
    }

    @Test
    fun `find by uuid matches dashed and undashed forms`() {
        list.add("1f8f6d2c-3c4b-4b8a-9c2d-5e6f7a8b9c0d", "steve", "", "")

        assertEquals("steve", list.find(byUuid = "1f8f6d2c-3c4b-4b8a-9c2d-5e6f7a8b9c0d")?.name)
        assertEquals("steve", list.find(byUuid = "1f8f6d2c3c4b4b8a9c2d5e6f7a8b9c0d")?.name)
        assertNull(list.find(byUuid = "uuid-2"))
    }

    @Test
    fun `remove accepts a name or a uuid`() {
        list.add("uuid-1", "steve", "", "")
        list.add("uuid-2", "alex", "", "")

        assertTrue(list.remove("STEVE"))
        assertFalse(list.remove("steve"))
        assertTrue(list.remove("uuid-2"))
        assertFalse(list.remove("uuid-2"))
        assertTrue(list.entries.isEmpty())
    }

    @Test
    fun `find by name looks at names only and find by uuid at uuids only`() {
        // Entry A's uuid happens to look like a name; entry B's name looks like a uuid.
        list.add("steve", "alex", "", "")
        list.add("uuid-2", "steve", "", "")

        assertEquals("uuid-2", list.find(byName = "steve")?.uuid)
        assertEquals("alex", list.find(byUuid = "steve")?.name)
        assertNull(list.find(byUuid = "alex"))
    }

    @Test
    fun `a blank uuid upserts by name instead of adding a duplicate row`() {
        list.add("", "Steve", "first", "")
        list.add("", "STEVE", "second", "2026-11-26T10:00:00Z")

        assertEquals(1, list.entries.size)
        assertEquals("steve", list.entries[0].name)
        assertEquals("second", list.entries[0].reason)
        assertEquals("2026-11-26T10:00:00Z", list.entries[0].addedAt)
    }

    @Test
    fun `a blank uuid updates an already resolved row by name and keeps its uuid`() {
        list.add("uuid-1", "steve", "", "")
        list.add("", "steve", "later reason", "")

        assertEquals(1, list.entries.size)
        assertEquals("uuid-1", list.entries[0].uuid)
        assertEquals("later reason", list.entries[0].reason)
    }
}
