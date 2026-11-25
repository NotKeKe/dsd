package com.notkeke.dsd.core.net

import com.notkeke.dsd.support.FakeClock
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class TtlCacheTest {

    private val clock = FakeClock()
    private val cache = TtlCache<String, String>(ttlMillis = 180_000, clock = clock)

    @Test
    fun `returns the value before the ttl expires`() {
        cache.put("uuid:steve", "abc")
        clock.advance(179_999)
        assertEquals("abc", cache.get("uuid:steve"))
    }

    @Test
    fun `drops the value exactly at the ttl boundary`() {
        cache.put("uuid:steve", "abc")
        clock.advance(180_000)
        assertNull(cache.get("uuid:steve"))
        assertEquals(0, cache.size)
    }

    @Test
    fun `writing again restarts the ttl`() {
        cache.put("uuid:steve", "abc")
        clock.advance(120_000)
        cache.put("uuid:steve", "def")
        clock.advance(120_000)
        assertEquals("def", cache.get("uuid:steve"))
    }

    @Test
    fun `keys are normalised before use`() {
        val caseInsensitive = TtlCache<String, String>(
            ttlMillis = 1_000,
            clock = clock,
            normalize = { it.lowercase() },
        )
        caseInsensitive.put("uuid:STEVE", "abc")
        assertEquals("abc", caseInsensitive.get("uuid:steve"))
        assertEquals(1, caseInsensitive.size)
    }

    @Test
    fun `evicts the oldest entry when max size is exceeded`() {
        val small = TtlCache<String, String>(ttlMillis = 10_000, clock = clock, maxSize = 2)
        small.put("a", "1")
        small.put("b", "2")
        small.put("c", "3")
        assertEquals(2, small.size)
        assertNull(small.get("a"))
        assertEquals("2", small.get("b"))
        assertEquals("3", small.get("c"))
    }

    @Test
    fun `get on a miss does not store anything`() {
        assertNull(cache.get("uuid:nobody"))
        assertEquals(0, cache.size)
    }

    @Test
    fun `clear removes everything`() {
        cache.put("a", "1")
        cache.clear()
        assertEquals(0, cache.size)
        assertNull(cache.get("a"))
    }
}
