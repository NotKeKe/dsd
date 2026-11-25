package com.notkeke.dsd.core.config

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class ConfigStoreTest {

    @TempDir
    lateinit var dir: Path

    private fun store(name: String = "config.json"): ConfigStore = ConfigStore(dir.resolve(name))

    @Test
    fun `missing file loads defaults without creating anything`() {
        val store = store()
        store.load()

        assertEquals(DsdConfig(), store.config)
        assertFalse(Files.exists(dir.resolve("config.json")))
    }

    @Test
    fun `save and load round trip`() {
        val store = store()
        store.load()
        store.update { it.api.key = "TEST-KEY-0000" }
        assertTrue(store.saveNow())

        val reloaded = store()
        reloaded.load()
        assertEquals("TEST-KEY-0000", reloaded.config.api.key)
    }

    @Test
    fun `updates mark the store dirty and flush clears it`() {
        val store = store()
        store.load()
        assertFalse(store.isDirty)

        store.update { it.stats.onPartyFinderJoin = false }
        assertTrue(store.isDirty)
        assertTrue(store.flushIfDirty())
        assertFalse(store.isDirty)

        assertFalse(store.flushIfDirty(), "nothing to write once clean")
    }

    @Test
    fun `writing is atomic and leaves no temp file behind`() {
        val store = store()
        store.load()
        store.update { it.ui.openKey = "key.keyboard.g" }
        store.saveNow()

        assertTrue(Files.exists(dir.resolve("config.json")))
        val leftovers = Files.list(dir).use { paths ->
            paths.filter { it.fileName.toString().endsWith(".tmp") }.toList()
        }
        assertTrue(leftovers.isEmpty(), "temporary files must be moved into place: $leftovers")
    }

    @Test
    fun `corrupted file is backed up and replaced with defaults`() {
        val file = dir.resolve("config.json")
        Files.writeString(file, "{ this is not json")

        val store = ConfigStore(file)
        store.load()

        assertEquals(DsdConfig(), store.config)
        assertTrue(Files.exists(dir.resolve("config.json.bak")), "the broken file must be preserved")

        store.update { it.api.key = "RECOVERED" }
        store.saveNow()
        val reloaded = ConfigStore(file)
        reloaded.load()
        assertEquals("RECOVERED", reloaded.config.api.key)
    }

    @Test
    fun `save failures are reported instead of thrown`() {
        val blocker = dir.resolve("blocked")
        Files.createFile(blocker)
        // Use the file itself as a directory so the write must fail.
        val store = ConfigStore(blocker.resolve("config.json"))
        store.load()
        assertFalse(store.saveNow())
    }
}
