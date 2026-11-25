package com.notkeke.dsd.stats

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The nine-entry "dungeon kit" table and its display order are documented in `docs/spec/stats.md` §7.
 */
class ItemScannerTest {

    private val allLabels = listOf(
        "Claymore", "Gyro", "Ice Spray", "Spring Boots", "Terminator",
        "Wither Blade", "Spirit", "EDrag", "GDrag",
    )

    @Test
    fun `nothing owned means everything is missing in table order`() {
        val counts = ItemScanner.count(emptyList(), emptyList())
        assertEquals(emptyList<OwnedEntry>(), counts.owned)
        assertEquals(allLabels, counts.missing)
        assertEquals(0, counts.distinctOwned)
    }

    @Test
    fun `each table id maps to its label`() {
        val ids = listOf(
            "DARK_CLAYMORE", "GYROKINETIC_WAND", "ICE_SPRAY_WAND",
            "SPRING_BOOTS", "TERMINATOR",
        )
        val counts = ItemScanner.count(ids.map { ScannedItem(it) }, emptyList())
        assertEquals(listOf("Claymore", "Gyro", "Ice Spray", "Spring Boots", "Terminator"), counts.owned.map { it.label })
        assertEquals(listOf("Wither Blade", "Spirit", "EDrag", "GDrag"), counts.missing)
    }

    @Test
    fun `duplicate copies are counted while owned stays distinct`() {
        val counts = ItemScanner.count(
            listOf(ScannedItem("TERMINATOR"), ScannedItem("TERMINATOR", abilityScroll = false)),
            emptyList(),
        )
        assertEquals(listOf(OwnedEntry("Terminator", 2)), counts.owned)
        assertEquals(1, counts.distinctOwned)
        assertTrue("Terminator" !in counts.missing)
    }

    @Test
    fun `the wither blade is inferred from an ability scroll`() {
        val counts = ItemScanner.count(
            listOf(ScannedItem("HYPERION", abilityScroll = true), ScannedItem("VALKYRIE", abilityScroll = true)),
            emptyList(),
        )
        assertEquals(listOf(OwnedEntry("Wither Blade", 2)), counts.owned)
        assertTrue("Wither Blade" !in counts.missing)
    }

    @Test
    fun `pets are matched case-insensitively`() {
        val counts = ItemScanner.count(
            emptyList(),
            listOf("SPIRIT", "Ender_Dragon", "golden_dragon"),
        )
        assertEquals(listOf(OwnedEntry("Spirit", 1), OwnedEntry("EDrag", 1), OwnedEntry("GDrag", 1)), counts.owned)
        assertEquals(listOf("Claymore", "Gyro", "Ice Spray", "Spring Boots", "Terminator", "Wither Blade"), counts.missing)
    }

    @Test
    fun `owned keeps table order regardless of scan order`() {
        val counts = ItemScanner.count(
            listOf(ScannedItem("TERMINATOR"), ScannedItem("DARK_CLAYMORE"), ScannedItem("ICE_SPRAY_WAND")),
            listOf("GOLDEN_DRAGON"),
        )
        assertEquals(listOf("Claymore", "Ice Spray", "Terminator", "GDrag"), counts.owned.map { it.label })
    }

    @Test
    fun `unknown items and ids are ignored`() {
        val counts = ItemScanner.count(
            listOf(ScannedItem("ASPECT_OF_THE_END"), ScannedItem(null), ScannedItem(null, abilityScroll = false)),
            listOf("BABY_YETI"),
        )
        assertEquals(emptyList<OwnedEntry>(), counts.owned)
        assertEquals(allLabels, counts.missing)
    }
}
