package com.notkeke.dsd.core.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The owner's rule: after saving, the UI shows the first 5 characters and hides the rest with '*'.
 */
class MaskTest {

    private val hypixelKey = "01234567-89ab-cdef-0123-456789abcdef"

    @Test
    fun `shows the first five characters and stars the rest`() {
        val masked = Mask.apiKey(hypixelKey)
        assertEquals("01234" + "*".repeat(31), masked)
        assertEquals(hypixelKey.length, masked.length)
    }

    @Test
    fun `never leaks the tail of the key`() {
        val masked = Mask.apiKey(hypixelKey)
        assertFalse(masked.contains("abcdef"))
        assertFalse(masked.contains(hypixelKey))
    }

    @Test
    fun `six characters keep five visible and star one`() {
        assertEquals("abcde*", Mask.apiKey("abcdef"))
    }

    @Test
    fun `five characters or fewer are fully hidden`() {
        assertEquals("*****", Mask.apiKey("abcde"))
        assertEquals("****", Mask.apiKey("abcd"))
    }

    @Test
    fun `empty key reports not set`() {
        assertEquals("(not set)", Mask.apiKey(""))
        assertEquals("(not set)", Mask.apiKey("   "))
    }

    @Test
    fun `surrounding whitespace from the config file is ignored`() {
        assertEquals("abcde*", Mask.apiKey("  abcdef\n"))
    }

    @Test
    fun `duplicate star padding is capped for absurdly long keys`() {
        val masked = Mask.apiKey("x".repeat(200))
        assertEquals(5 + 40, masked.length)
        assertTrue(masked.startsWith("xxxxx"))
        assertTrue(masked.drop(5).all { it == '*' })
    }
}
