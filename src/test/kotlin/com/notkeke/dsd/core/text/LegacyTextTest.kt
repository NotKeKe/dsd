package com.notkeke.dsd.core.text

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Hypixel returns legacy `§`-coded strings inside NBT (item names and lore). DSD converted those to
 * chat components with these exact rules; colours reset styles, style codes accumulate, `§r` resets
 * everything to plain.
 */
class LegacyTextTest {

    @Test
    fun `plain text keeps the default style`() {
        val text = LegacyText.parse("Depth Strider III")
        assertEquals("Depth Strider III", text.plain)
        assertEquals(1, text.spans.size)
        assertEquals(TextStyle(), text.spans.single().style)
    }

    @Test
    fun `colour codes split spans and set the colour`() {
        val text = LegacyText.parse("§7Cata: §e56.26")
        assertEquals("Cata: 56.26", text.plain)
        assertEquals(2, text.spans.size)
        assertEquals(TextStyle(color = TextColor.GRAY), text.spans[0].style)
        assertEquals(TextStyle(color = TextColor.YELLOW), text.spans[1].style)
    }

    @Test
    fun `styles accumulate until reset`() {
        val text = LegacyText.parse("§c§lRED BOLD§r plain")
        assertEquals("RED BOLD plain", text.plain)
        assertEquals(TextStyle(color = TextColor.RED, bold = true), text.spans[0].style)
        assertEquals(TextStyle(), text.spans[1].style)
    }

    @Test
    fun `a colour code resets previously applied styles`() {
        val text = LegacyText.parse("§lBOLD§aGREEN")
        assertEquals(TextStyle(bold = true), text.spans[0].style)
        assertEquals(
            TextStyle(color = TextColor.GREEN),
            text.spans[1].style,
            "setting a colour must clear bold/italic/... like vanilla does",
        )
    }

    @Test
    fun `all style codes are supported`() {
        val text = LegacyText.parse("§k§m§n§o§labc")
        val style = text.spans.single().style
        assertEquals(true, style.obfuscated)
        assertEquals(true, style.strikethrough)
        assertEquals(true, style.underlined)
        assertEquals(true, style.italic)
        assertEquals(true, style.bold)
    }

    @Test
    fun `unicode section sign and escaped form both work`() {
        assertEquals("hi", LegacyText.parse("\u00a7ahi").plain)
        assertEquals(TextColor.GREEN, LegacyText.parse("\u00a7ahi").spans.single().style.color)
        assertEquals(TextColor.GREEN, LegacyText.parse("§ahi").spans.single().style.color)
    }

    @Test
    fun `trailing or lone section signs are dropped safely`() {
        assertEquals("abc", LegacyText.parse("§aabc§").plain)
        assertEquals("", LegacyText.parse("§").plain)
    }

    @Test
    fun `unknown codes are ignored without breaking the line`() {
        val text = LegacyText.parse("§zhello")
        assertEquals("hello", text.plain)
        assertEquals(1, text.spans.size)
    }

    @Test
    fun `empty input produces empty text`() {
        assertEquals("", LegacyText.parse("").plain)
        assertEquals(0, LegacyText.parse("").spans.size)
    }
}
