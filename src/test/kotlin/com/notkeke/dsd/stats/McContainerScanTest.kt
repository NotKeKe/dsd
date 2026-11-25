package com.notkeke.dsd.stats

import com.notkeke.dsd.mc.McContainerScan
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The Hypixel containers are base64+gzip NBT. Fixtures are hand-built (the `.b64` files under
 * `fixtures/stats`), with fake loot only; the `i` list order for armour is boots → helmet, as the API
 * sends it.
 */
class McContainerScanTest {

    private fun fixture(name: String): String =
        checkNotNull(javaClass.getResource("/fixtures/stats/$name")) { "missing fixture $name" }.readText().trim()

    @Test
    fun `items expose their skyblock id and the ability scroll flag`() {
        val items = McContainerScan.scanItems(listOf(fixture("items-container.b64")))

        assertEquals(
            listOf(
                ScannedItem("TERMINATOR"),
                ScannedItem("HYPERION", abilityScroll = true),
                ScannedItem("DARK_CLAYMORE"),
                ScannedItem(null),
                ScannedItem("DARK_CLAYMORE"),
            ),
            items,
        )
    }

    @Test
    fun `armour is reversed into helmet to boots order and keeps only DSD lore`() {
        val armor = McContainerScan.scanArmor(fixture("armor-container.b64"))

        assertEquals(4, armor.size)
        assertEquals("\u00a77Necron's Helmet", armor[0].name)
        assertFalse(armor[1].isPresent)
        assertEquals("\u00a77Necron's Leggings", armor[2].name)
        assertEquals("\u00a77Necron's Boots", armor[3].name)
        // The ability prose line is dropped; the stat line and the enchant line survive.
        assertEquals(
            listOf("\u00a77Defense: \u00a7a+123", "\u00a7dLegion V, \u00a79Growth VI"),
            armor[3].lore,
        )
    }

    @Test
    fun `missing or undecodable payloads degrade to empty slots`() {
        assertEquals(ArmorSlot.NONE, McContainerScan.scanArmor(null))
        assertEquals(ArmorSlot.NONE, McContainerScan.scanArmor("not base64 at all"))
        assertTrue(McContainerScan.scanItems(listOf("not base64 at all")).isEmpty())
    }

    @Test
    fun `one bad container does not discard the good ones`() {
        val items = McContainerScan.scanItems(listOf("not base64 at all", fixture("items-container.b64")))

        assertEquals(5, items.size)
        assertEquals("TERMINATOR", items.first().skyblockId)
    }
}
