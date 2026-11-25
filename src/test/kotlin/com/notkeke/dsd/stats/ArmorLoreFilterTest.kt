package com.notkeke.dsd.stats

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * DSD keeps exactly two kinds of armour lore line: stat lines and enchantment lines.
 * The rules are the two regexes documented in `docs/spec/stats.md` §6.
 */
class ArmorLoreFilterTest {

    @Test
    fun `stat lines are kept`() {
        assertTrue(ArmorLoreFilter.keep("\u00a77Defense: \u00a7a+123"))
        assertTrue(ArmorLoreFilter.keep("\u00a77Critical Chance: \u00a79+10%"))
        assertTrue(ArmorLoreFilter.keep("\u00a77Bonus Attack Speed: \u00a7e+2%"))
        assertTrue(ArmorLoreFilter.keep("\u00a77Health: \u00a7c-50"))
        assertTrue(ArmorLoreFilter.keep("\u00a77Strength: \u00a7c123"))
    }

    @Test
    fun `enchantment lines are kept`() {
        assertTrue(ArmorLoreFilter.keep("\u00a7dLegion V, \u00a79Growth VI"))
        assertTrue(ArmorLoreFilter.keep("\u00a79Smite VII"))
        assertTrue(ArmorLoreFilter.keep("\u00a79Dragon Hunter V"))
        assertTrue(ArmorLoreFilter.keep("\u00a79First-Strike IV"))
    }

    @Test
    fun `ability prose is dropped`() {
        assertFalse(ArmorLoreFilter.keep("\u00a76Ability: \u00a7eIncreases your damage"))
        assertFalse(ArmorLoreFilter.keep("\u00a77When equipped, this item grants extra speed"))
        assertFalse(ArmorLoreFilter.keep("\u00a78This item can be reforged!"))
        assertFalse(ArmorLoreFilter.keep(""))
    }

    @Test
    fun `a colon guard keeps prose that merely looks like an enchantment list`() {
        assertFalse(ArmorLoreFilter.keep("\u00a7dLegion V, \u00a79Growth VI: indeed"))
    }

    @Test
    fun `malformed values are dropped`() {
        // "Mana" is a stat label but the value does not start with a number or sign.
        assertFalse(ArmorLoreFilter.keep("\u00a77Mana: \u00a7bnone"))
        // Rarity/pet lines are not enchantments.
        assertFalse(ArmorLoreFilter.keep("\u00a75\u00a7lLEGENDARY"))
    }
}
