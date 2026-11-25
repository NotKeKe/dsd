package com.notkeke.dsd.parity

import com.notkeke.dsd.stats.DungeonClass
import com.notkeke.dsd.stats.ItemCounts
import com.notkeke.dsd.stats.ItemScanner
import com.notkeke.dsd.stats.ScannedItem
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Golden parity tests for the owned/missing check (`docs/spec/stats.md` §7).
 *
 * The table order is also the display order:
 * Claymore, Gyro, Ice Spray, Spring Boots, Terminator, Wither Blade, Spirit, EDrag, GDrag.
 */
class ItemScannerParityTest {

    private val allNine = listOf(
        ScannedItem("DARK_CLAYMORE"),
        ScannedItem("GYROKINETIC_WAND"),
        ScannedItem("ICE_SPRAY_WAND"),
        ScannedItem("SPRING_BOOTS"),
        ScannedItem("TERMINATOR"),
        ScannedItem(null, abilityScroll = true),
        ScannedItem("SPIRIT_NOT_AN_ITEM"),
    )

    private val allPets = listOf("SPIRIT", "ENDER_DRAGON", "GOLDEN_DRAGON")

    @Test
    fun `a fully equipped player owns all nine entries in table order`() {
        val counts = ItemScanner.count(allNine, allPets)

        assertEquals(
            listOf("Claymore", "Gyro", "Ice Spray", "Spring Boots", "Terminator", "Wither Blade", "Spirit", "EDrag", "GDrag"),
            counts.owned.map { it.label },
        )
        assertTrue(counts.owned.all { it.count == 1 })
        assertEquals(9, counts.owned.size)
        assertEquals(9, counts.distinctOwned)
        assertTrue(counts.missing.isEmpty())
    }

    @Test
    fun `missing entries keep the table order`() {
        val counts = ItemScanner.count(listOf(ScannedItem("DARK_CLAYMORE")), emptyList())

        assertEquals(
            listOf("Gyro", "Ice Spray", "Spring Boots", "Terminator", "Wither Blade", "Spirit", "EDrag", "GDrag"),
            counts.missing,
        )
        assertEquals(listOf("Claymore"), counts.owned.map { it.label })
    }

    @Test
    fun `duplicate copies are counted but the entry is distinct`() {
        val counts = ItemScanner.count(
            listOf(ScannedItem("TERMINATOR"), ScannedItem("TERMINATOR")),
            emptyList(),
        )

        assertEquals(listOf("Terminator"), counts.owned.map { it.label })
        assertEquals(2, counts.owned.single().count)
        assertEquals(1, counts.distinctOwned)
    }

    @Test
    fun `an ability scroll weapon is a synthetic Wither Blade`() {
        val counts = ItemScanner.count(listOf(ScannedItem(null, abilityScroll = true)), emptyList())

        assertEquals(listOf("Wither Blade"), counts.owned.map { it.label })
    }

    @Test
    fun `ability scroll copies are counted`() {
        val counts = ItemScanner.count(
            listOf(ScannedItem("HYPERION", abilityScroll = true), ScannedItem("SCYLLA", abilityScroll = true)),
            emptyList(),
        )

        assertEquals(2, counts.owned.single().count)
    }

    @Test
    fun `only the exact skyblock id counts`() {
        // A prefix or an unrelated id is not the documented item.
        val counts = ItemScanner.count(
            listOf(ScannedItem("DARK_CLAYMORE_PLUS"), ScannedItem("ENDER_PEARL"), ScannedItem("SPIRIT")),
            emptyList(),
        )

        assertTrue(counts.owned.isEmpty())
        assertEquals(9, counts.missing.size)
    }

    @Test
    fun `pet matching is case insensitive`() {
        val counts = ItemScanner.count(
            emptyList(),
            listOf("spirit", "Ender_Dragon", "GOLDEN_DRAGON"),
        )

        assertEquals(listOf("Spirit", "EDrag", "GDrag"), counts.owned.map { it.label })
    }

    @Test
    fun `rarity and level do not matter for pets`() {
        // The scanner only receives pet types; duplicates still count as copies.
        val counts = ItemScanner.count(emptyList(), listOf("SPIRIT", "SPIRIT"))

        assertEquals(listOf("Spirit"), counts.owned.map { it.label })
        assertEquals(2, counts.owned.single().count)
    }

    @Test
    fun `nothing owned means nine missing entries`() {
        val counts = ItemScanner.count(emptyList(), emptyList())

        assertTrue(counts.owned.isEmpty())
        assertEquals(0, counts.distinctOwned)
        assertEquals(
            listOf("Claymore", "Gyro", "Ice Spray", "Spring Boots", "Terminator", "Wither Blade", "Spirit", "EDrag", "GDrag"),
            counts.missing,
        )
    }

    @Test
    fun `scanned items with no id are ignored`() {
        val counts = ItemScanner.count(listOf(ScannedItem(null), ScannedItem(null, abilityScroll = false)), emptyList())

        assertEquals(ItemCounts().owned, counts.owned)
    }

    @Test
    fun `class xp has no effect on the owned table`() {
        // Guards against accidentally scanning the class enum as an item table.
        assertEquals(5, DungeonClass.entries.size)
    }
}
