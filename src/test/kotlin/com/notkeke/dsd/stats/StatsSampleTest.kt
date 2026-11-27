package com.notkeke.dsd.stats

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The bundled sample is what `/dsd → Stats Display → Show sample stats` prints. It must parse and
 * render without any network access.
 */
class StatsSampleTest {

    @Test
    fun `the sample profile parses into a populated model`() {
        val stats = StatsSample.stats()

        assertEquals("DSD", stats.name)
        assertEquals(LevelProgress(50, 50.0), stats.catacombs)
        assertEquals(1234L, stats.secrets)
        assertEquals(318L, stats.totalRuns)
        assertEquals(1234L, stats.magicalPower)
        assertEquals(4, stats.armor.size)
        assertEquals(3, stats.armor.count { it.isPresent })
        assertEquals(5, stats.items.distinctOwned) // Claymore, Terminator, Wither Blade, Spirit, EDrag
        assertEquals(listOf("SPIRIT", "ENDER_DRAGON"), stats.pets)
    }

    @Test
    fun `the sample renders the eight lines with all three tooltips`() {
        val lines = StatsFormatter.format(StatsSample.stats())

        assertEquals(8, lines.size)
        assertEquals("---------- DSD ----------", lines.first().plain)
        assertTrue(lines[3].spans.first { it.text == "Normal" }.hover.isNotEmpty())
        assertTrue(lines[4].spans.first { it.text == "⛑" }.hover.isNotEmpty())
        assertTrue(lines[5].spans.first { it.text == "✔ " }.hover.isNotEmpty())
        assertTrue(lines[6].plain.startsWith("Missing: "))
        assertEquals("--------------------", lines.last().plain)
    }
}
