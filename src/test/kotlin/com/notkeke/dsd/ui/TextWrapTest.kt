package com.notkeke.dsd.ui

import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Pixel-accurate word wrap for one-line UI descriptions, seam 19.
 *
 * The `ChoiceScreen` used to draw an option's explanation verbatim, so a long paragraph ran past the
 * dark panel. `TextWrap` is the pure decision (the screen only supplies the real font measurement), so
 * the contract is pinned here with a fake `measure`: six pixels per character.
 */
class TextWrapTest {

    private val measure: (String) -> Int = { it.length * 6 }

    @Test
    fun `text that already fits is returned untouched as one line`() {
        assertEquals(listOf("Class = hotkeys"), TextWrap.wrap("Class = hotkeys", 200, measure))
    }

    @Test
    fun `greedy word wrap fills a line before starting the next one`() {
        assertEquals(listOf("aaaa bbbb", "cccc"), TextWrap.wrap("aaaa bbbb cccc", 60, measure))
    }

    @Test
    fun `a word that fits on a fresh line is never split`() {
        assertEquals(listOf("aaaaaaaaaa", "bb"), TextWrap.wrap("aaaaaaaaaa bb", 66, measure))
    }

    @Test
    fun `a word wider than the whole line is hard broken`() {
        assertEquals(listOf("abcdef", "ghij"), TextWrap.wrap("abcdefghij", 36, measure))
    }

    @Test
    fun `a hard-split remainder continues like a normal word`() {
        // 66 px = 11 chars: the remainder "lmno" must be able to share the next line with "pq",
        // not be flushed as a line of its own (3 lines would mean 12 px of wasted width).
        assertEquals(
            listOf("abcdefghijk", "lmno pq"),
            TextWrap.wrap("abcdefghijklmno pq", 66, measure),
        )
    }

    @Test
    fun `wrapping loses and duplicates no words`() {
        val text = "the quick brown fox jumps over the lazy dog"

        val lines = TextWrap.wrap(text, 120, measure)

        assertTrue(lines.size > 1, "the sample must actually wrap")
        assertEquals(text, lines.joinToString(" "))
        lines.forEach { line -> assertEquals(line.trim(), line, "stray space in '$line'") }
    }

    @Test
    fun `the shipped Class paragraph stays within the width under a synthetic 6 px metric`() {
        // Synthetic metric on purpose: the real font is only exercised in-game. This pins the wrap
        // contract for the shipped copy, not the exact glyph widths.
        val paragraph = classParagraph()

        for (width in listOf(480, 300)) {
            val lines = TextWrap.wrap(paragraph, width, measure)

            assertTrue(lines.all { it.isNotEmpty() }, "no blank line at width $width")
            lines.forEach { line ->
                assertTrue(measure(line) <= width, "line '$line' is wider than $width")
            }
            assertEquals(paragraph, lines.joinToString(" "))
        }
    }

    @Test
    fun `empty text yields a single empty line`() {
        assertEquals(listOf(""), TextWrap.wrap("", 480, measure))
    }

    @Test
    fun `whitespace-only text yields a single empty line`() {
        assertEquals(listOf(""), TextWrap.wrap("   ", 480, measure))
    }

    @Test
    fun `a non-positive width passes the text through untouched`() {
        // Defensive: never a loop that cannot make progress.
        assertEquals(listOf("abc def"), TextWrap.wrap("abc def", 0, measure))
        assertEquals(listOf("abc def"), TextWrap.wrap("abc def", -5, measure))
    }

    @Test
    fun `a width too small for a single character emits the rest whole`() {
        // Degenerate measure (3 px for a 6 px character): the wrapper must still terminate.
        assertEquals(listOf("abcdef"), TextWrap.wrap("abcdef", 3, measure))
    }

    @Test
    fun `a candidate exactly as wide as the width is accepted`() {
        // 42 px = 7 chars, exactly "abc def"; the next word cannot follow on that line.
        assertEquals(listOf("abc def", "ghi"), TextWrap.wrap("abc def ghi", 42, measure))
    }

    @Test
    fun `runs of spaces collapse to one`() {
        assertEquals(listOf("a b"), TextWrap.wrap("a  b", 480, measure))
    }

    /** The shipped `Class` paragraph of the keybind-mode tooltip, read from the language file. */
    private fun classParagraph(): String {
        val stream = javaClass.getResourceAsStream("/assets/dsd/lang/en_us.json")
            ?: error("missing /assets/dsd/lang/en_us.json on the classpath")
        val lang = JsonParser.parseString(stream.reader().readText()).asJsonObject
        val tooltip = lang[TOOLTIP_KEY]?.asString
            ?: error("$TOOLTIP_KEY is missing from en_us.json")
        return tooltip.substringAfter('\n')
    }

    private companion object {
        const val TOOLTIP_KEY = "dsd.option.leap.keybind_mode.tooltip"
    }
}
