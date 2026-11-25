package com.notkeke.dsd.leap

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The configured leap message, from `docs/spec/leap.md` §5.
 *
 * Only the literal `{name}` token is substituted: `{0}`-style text must survive untouched, which is
 * why the renderer must never go through `String.format`.
 */
class LeapTemplateTest {

    @Test
    fun `renders the default template`() {
        assertEquals("Leaped to Keke", LeapTemplate.render("Leaped to {name}", "Keke"))
    }

    @Test
    fun `replaces every occurrence`() {
        assertEquals("Keke -> Keke", LeapTemplate.render("{name} -> {name}", "Keke"))
    }

    @Test
    fun `leaves other braces literal`() {
        assertEquals("Keke {0} {name2}", LeapTemplate.render("{name} {0} {name2}", "Keke"))
    }

    @Test
    fun `validates that the placeholder is present`() {
        assertTrue(LeapTemplate.validate("Leaped to {name}"))
        assertFalse(LeapTemplate.validate("Leaped to"))
        assertFalse(LeapTemplate.validate(""))
    }

    @Test
    fun `placeholder matching is case sensitive`() {
        assertFalse(LeapTemplate.validate("Leaped to {Name}"))
        assertEquals("Leaped to {Name}", LeapTemplate.render("Leaped to {Name}", "Keke"))
    }

    @Test
    fun `renders an empty template to an empty message`() {
        assertEquals("", LeapTemplate.render("", "Keke"))
    }
}
