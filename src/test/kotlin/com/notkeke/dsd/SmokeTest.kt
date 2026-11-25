package com.notkeke.dsd

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SmokeTest {

    @Test
    fun `mod identity matches the fabric mod id`() {
        assertEquals("dsd", Dsd.ID)
        assertEquals("DSD", Dsd.NAME)
    }
}
