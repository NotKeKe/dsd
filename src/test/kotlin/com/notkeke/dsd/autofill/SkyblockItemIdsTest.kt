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
    fun `resolve prefers the custom data id over every other source`() {
        assertEquals(
            "CUSTOM_ITEM",
            SkyblockItemIds.resolve(
                customDataId = "skyblock:custom_item",
                nameKey = "skyblock:NAME_KEY",
                legacyId = "LEGACY_ID",
                registryId = "minecraft:ender_pearl",
            ),
        )
    }

    @Test
    fun `resolve prefers a skyblock translate key over the legacy and registry ids`() {
        assertEquals(
            "NAME_KEY",
            SkyblockItemIds.resolve(
                customDataId = null,
                nameKey = "skyblock:name_key",
                legacyId = "LEGACY_ID",
                registryId = "minecraft:ender_pearl",
            ),
        )
    }

    @Test
    fun `resolve prefers the legacy extra attributes id over the registry fallback`() {
        assertEquals(
            "LEGACY_ID",
            SkyblockItemIds.resolve(
                customDataId = null,
                nameKey = "minecraft:item.ender_pearl",
                legacyId = "legacy_id",
                registryId = "minecraft:ender_pearl",
            ),
        )
    }

    @Test
    fun `resolve falls back to the vanilla registry id`() {
        assertEquals(
            "ENDER_PEARL",
            SkyblockItemIds.resolve(
                customDataId = null,
                nameKey = null,
                legacyId = null,
                registryId = "minecraft:ender_pearl",
            ),
        )
        assertEquals(
            "GRASS_BLOCK",
            SkyblockItemIds.resolve(
                customDataId = null,
                nameKey = null,
                legacyId = "",
                registryId = "minecraft:grass_block",
            ),
        )
    }

    @Test
    fun `resolve returns null when no source identifies the item`() {
        assertNull(
            SkyblockItemIds.resolve(
                customDataId = "",
                nameKey = "item.minecraft.ender_pearl",
                legacyId = null,
                registryId = null,
            ),
        )
        assertNull(SkyblockItemIds.resolve(customDataId = null, nameKey = null, legacyId = null, registryId = null))
    }
}
