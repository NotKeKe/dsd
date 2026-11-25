package com.notkeke.dsd.parity

import com.notkeke.dsd.stats.ArmorLoreFilter
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Golden parity tests for DSD's two lore-retention rules (`docs/spec/stats.md` §6).
 *
 * The rules are transcribed from DSD's Python regexes:
 * * stat lines: `^§7[A-Za-z][A-Za-z ']*: §[0-9a-f](?:\[|[+-]?\d)`
 * * enchant lines: no `": "`, and every `", "`-separated part (codes stripped) matches
 *   `^[A-Z][A-Za-z'\- ]+ [IVX]{1,4}$`
 */
class ArmorLoreFilterParityTest {

    @Test
    fun `stat lines are kept`() {
        assertTrue(ArmorLoreFilter.keep("§7Defense: §a+123"))
        assertTrue(ArmorLoreFilter.keep("§7Health: §a+320"))
        assertTrue(ArmorLoreFilter.keep("§7Crit Damage: §a+30%"))
        assertTrue(ArmorLoreFilter.keep("§7Speed: §a+25"))
    }

    @Test
    fun `bracketed stat values are kept`() {
        // DSD's regex explicitly accepts `[` after the colour code (e.g. "§a[+123]").
        assertTrue(ArmorLoreFilter.keep("§7Defense: §a[+123]"))
    }

    @Test
    fun `enchant lines are kept, including comma separated ones`() {
        assertTrue(ArmorLoreFilter.keep("§dLegion V, §9Growth VI"))
        assertTrue(ArmorLoreFilter.keep("§6Growth VI"))
        assertTrue(ArmorLoreFilter.keep("§9Protection VI, §9Growth VI"))
        assertTrue(ArmorLoreFilter.keep("§6Sharpness VII"))
    }

    @Test
    fun `ability prose is dropped`() {
        assertFalse(ArmorLoreFilter.keep("§6Ability: Spring Boots §e§lSNEAK"))
        assertFalse(ArmorLoreFilter.keep("§6Ability: Gravity Storm §e§lRIGHT CLICK"))
    }

    @Test
    fun `flavour text is dropped`() {
        assertFalse(ArmorLoreFilter.keep("§8This item can be reforged!"))
        assertFalse(ArmorLoreFilter.keep("§7Ancient Bonus: §7Grants +10 Intelligence"))
        assertFalse(ArmorLoreFilter.keep("§7Just some flavour text"))
        assertFalse(ArmorLoreFilter.keep(""))
    }

    @Test
    fun `stat-like lines without a value are dropped`() {
        assertFalse(ArmorLoreFilter.keep("§7Defense: §7"))
        assertFalse(ArmorLoreFilter.keep("Defense: +123"))
    }

    @Test
    fun `enchant rules are strict about formatting and roman numerals`() {
        assertFalse(ArmorLoreFilter.keep("§dLegion V, §9Growth 6"), "arabic numerals are not enchant levels")
        assertFalse(ArmorLoreFilter.keep("§dLegion V: §9Growth VI"), "an enchant line never contains ': '")
        assertFalse(ArmorLoreFilter.keep("§dlegion V, §9Growth VI"), "part names start with an upper-case letter")
    }
}
