package com.notkeke.dsd.core.util

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class PlayerNameTest {

    @Test
    fun `accepts normal minecraft names`() {
        assertEquals("NotKeKe", PlayerName.normalize("NotKeKe"))
        assertEquals("abc", PlayerName.normalize("abc"))
        assertEquals("a_b_1", PlayerName.normalize("a_b_1"))
        assertEquals("A".repeat(16), PlayerName.normalize("A".repeat(16)))
    }

    @Test
    fun `trims surrounding whitespace`() {
        assertEquals("steve", PlayerName.normalize("  steve  "))
    }

    @Test
    fun `rejects names that are too short or too long`() {
        assertNull(PlayerName.normalize("ab"))
        assertNull(PlayerName.normalize(""))
        assertNull(PlayerName.normalize("A".repeat(17)))
    }

    @Test
    fun `rejects invalid characters`() {
        assertNull(PlayerName.normalize("bad name"))
        assertNull(PlayerName.normalize("steve!"))
        assertNull(PlayerName.normalize("stève"))
        assertNull(PlayerName.normalize("[MVP] steve"))
    }
}
