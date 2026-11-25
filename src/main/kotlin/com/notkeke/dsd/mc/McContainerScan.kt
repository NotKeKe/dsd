package com.notkeke.dsd.mc

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.stats.ArmorLoreFilter
import com.notkeke.dsd.stats.ArmorSlot
import com.notkeke.dsd.stats.ScannedItem
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.NbtAccounter
import net.minecraft.nbt.NbtIo
import java.io.ByteArrayInputStream
import java.util.Base64

/**
 * The only place where Minecraft's NBT classes meet the stats feature.
 *
 * Hypixel ships inventory data as base64-encoded, gzip-compressed NBT whose root compound holds an
 * `i` list of item stacks. This adapter turns that into the plain [ScannedItem] / [ArmorSlot] models;
 * every decision (which item counts, which lore survives) stays in the pure classes.
 */
object McContainerScan {

    private const val ITEMS_KEY = "i"
    private const val TAG_KEY = "tag"
    private const val DISPLAY_KEY = "display"
    private const val NAME_KEY = "Name"
    private const val LORE_KEY = "Lore"
    private const val EXTRA_ATTRIBUTES_KEY = "ExtraAttributes"
    private const val ID_KEY = "id"
    private const val ABILITY_SCROLL_KEY = "ability_scroll"

    /** Decodes every container payload; one undecodable container is logged and skipped. */
    fun scanItems(payloads: List<String>): List<ScannedItem> = payloads.flatMap { payload ->
        val root = decode(payload) ?: return@flatMap emptyList()
        items(root).map(::scannedItem)
    }

    /**
     * Decodes `inventory.inv_armor.data` into four slots in display order (helmet .. boots).
     * The API stores them boots first, so the list is reversed.
     */
    fun scanArmor(payload: String?): List<ArmorSlot> {
        if (payload.isNullOrBlank()) return ArmorSlot.NONE
        val root = decode(payload) ?: return ArmorSlot.NONE
        val slots = items(root).map(::armorSlot).reversed()
        return List(4) { index -> slots.getOrElse(index) { ArmorSlot() } }
    }

    private fun decode(payload: String): CompoundTag? = runCatching {
        val compressed = Base64.getDecoder().decode(payload.trim())
        NbtIo.readCompressed(ByteArrayInputStream(compressed), NbtAccounter.unlimitedHeap())
    }.onFailure { error ->
        Dsd.logger.warn("[DSD] could not decode an NBT container: {}", error.toString())
    }.getOrNull()

    private fun items(root: CompoundTag): List<CompoundTag> {
        val list = root.getList(ITEMS_KEY).orElse(null) ?: return emptyList()
        return (0 until list.size).mapNotNull { index -> list.getCompound(index).orElse(null) }
    }

    private fun scannedItem(item: CompoundTag): ScannedItem {
        val attributes = item.getCompound(TAG_KEY).orElse(null)
            ?.getCompound(EXTRA_ATTRIBUTES_KEY)?.orElse(null)
            ?: return ScannedItem(null)
        val id = attributes.getString(ID_KEY).orElse(null)
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?.uppercase()
        return ScannedItem(id, abilityScroll = attributes.contains(ABILITY_SCROLL_KEY))
    }

    private fun armorSlot(item: CompoundTag): ArmorSlot {
        val display = item.getCompound(TAG_KEY).orElse(null)
            ?.getCompound(DISPLAY_KEY)?.orElse(null)
            ?: return ArmorSlot()
        val name = display.getString(NAME_KEY).orElse("")
        val loreTag = display.getList(LORE_KEY).orElse(null) ?: return ArmorSlot(name)
        val lore = (0 until loreTag.size)
            .mapNotNull { index -> loreTag.getString(index).orElse(null) }
            .filter(ArmorLoreFilter::keep)
        return ArmorSlot(name, lore)
    }
}
