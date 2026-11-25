package com.notkeke.dsd.autofill

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class SkyblockItemIdsTest {

    @Test
    fun `normalise trims and upper-cases`() {
        assertEquals("ENDER_PEARL", SkyblockItemIds.normalize("  ender_pearl "))
        assertEquals("HYPERION", SkyblockItemIds.normalize("hyperion"))
    }

    @Test
    fun `normalise strips a skyblock prefix`() {
        assertEquals("ENDER_PEARL", SkyblockItemIds.normalize("skyblock:ENDER_PEARL"))
        assertEquals("ENDER_PEARL", SkyblockItemIds.normalize("SKYBLOCK:ender_pearl"))
    }

    @Test
    fun `vanilla registry ids fall back to the path upper-cased`() {
        assertEquals("ENDER_PEARL", SkyblockItemIds.vanillaFallback("minecraft:ender_pearl"))
        assertEquals("ENDER_PEARL", SkyblockItemIds.vanillaFallback("ender_pearl"))
        assertEquals("GRASS_BLOCK", SkyblockItemIds.vanillaFallback("minecraft:grass_block"))
    }

    @Test
    fun `a translate key only yields an id when it is skyblock prefixed`() {
        assertEquals("ENDER_PEARL", SkyblockItemIds.fromTranslateKey("skyblock:ENDER_PEARL"))
        assertEquals("ENDER_PEARL", SkyblockItemIds.fromTranslateKey("skyblock:ender_pearl"))
        assertNull(SkyblockItemIds.fromTranslateKey("minecraft:item.ender_pearl"))
        assertNull(SkyblockItemIds.fromTranslateKey(null))
        assertNull(SkyblockItemIds.fromTranslateKey("skyblock:"))
    }
}
