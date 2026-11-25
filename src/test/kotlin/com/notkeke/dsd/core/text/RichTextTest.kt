package com.notkeke.dsd.core.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RichTextTest {

    @Test
    fun `plain text concatenates every span`() {
        val text = RichText.of(
            Span("Cata: ", TextStyle(TextColor.GRAY)),
            Span("56.26", TextStyle(TextColor.RED)),
        )
        assertEquals("Cata: 56.26", text.plain)
        assertEquals(2, text.spans.size)
        assertEquals(TextColor.RED, text.spans[1].style.color)
    }

    @Test
    fun `append keeps styles and order`() {
        val merged = RichText.text("a", TextColor.GREEN).append(RichText.text("b", TextColor.RED))
        assertEquals("ab", merged.plain)
        assertEquals(listOf(TextColor.GREEN, TextColor.RED), merged.spans.map { it.style.color })
    }

    @Test
    fun `withHover attaches the same tooltip to every span`() {
        val hover = listOf(RichText.text("line 1"), RichText.text("line 2"))
        val hovered = RichText.text("Armor", TextColor.AQUA).append(RichText.text(":")).withHover(hover)
        assertEquals(2, hovered.spans.size)
        assertTrue(hovered.spans.all { it.hover == hover })
        assertEquals("Armor:", hovered.plain)
    }

    @Test
    fun `empty text is empty`() {
        assertTrue(RichText.EMPTY.isEmpty())
        assertFalse(RichText.text("x").isEmpty())
        assertEquals("", RichText.EMPTY.plain)
    }

    @Test
    fun `concat flattens a list of rich texts`() {
        val merged = RichText.concat(listOf(RichText.text("x"), RichText.EMPTY, RichText.text("y")))
        assertEquals("xy", merged.plain)
        assertEquals(2, merged.spans.size)
    }
}
