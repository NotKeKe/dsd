package com.notkeke.dsd.core.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class DsdLineTest {

    @Test
    fun `the DSD prefix is aqua and the body keeps its own colour`() {
        assertEquals("DSD> ", DsdLine.PREFIX)

        val valid = DsdLine.text("API key is valid.", TextColor.GREEN)
        assertEquals("DSD> API key is valid.", valid.plain)
        assertEquals(2, valid.spans.size)
        assertEquals("DSD> ", valid.spans[0].text)
        assertEquals(TextColor.AQUA, valid.spans[0].style.color)
        assertEquals("API key is valid.", valid.spans[1].text)
        assertEquals(TextColor.GREEN, valid.spans[1].style.color)
        assertNotEquals(TextColor.AQUA, valid.spans[1].style.color)

        val invalid = DsdLine.text("Invalid API key", TextColor.RED)
        assertEquals("DSD> Invalid API key", invalid.plain)
        assertEquals(2, invalid.spans.size)
        assertEquals("DSD> ", invalid.spans[0].text)
        assertEquals(TextColor.AQUA, invalid.spans[0].style.color)
        assertEquals("Invalid API key", invalid.spans[1].text)
        assertEquals(TextColor.RED, invalid.spans[1].style.color)
    }
}
