package com.notkeke.dsd.mc

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.autofill.SkyblockItemIds
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.world.item.ItemStack

/**
 * Reads item identity and stack counts from the local player's main inventory (36 slots).
 *
 * This is the only `mc/` file that touches Minecraft item classes; everything above it reasons about
 * the plain `Map<String, Int>` returned by [counts] and the upper-case ids owned by
 * [SkyblockItemIds]. Armour, offhand and the ender chest are deliberately excluded.
 */
object McInventory {

    /** Hotbar (9) plus main inventory (27), matching DSD's scan. */
    private const val MAIN_SLOTS = 36

    /**
     * Total stack size per requested id. Every requested id is present in the result (0 when the
     * item is missing), which keeps the auto-fill planner a pure map lookup.
     */
    fun counts(itemIds: Collection<String>): Map<String, Int> {
        val wanted = itemIds.map { SkyblockItemIds.normalize(it) }.filter { it.isNotEmpty() }.toSet()
        if (wanted.isEmpty()) return emptyMap()

        val result = wanted.associateWithTo(LinkedHashMap()) { 0 }
        val player = Dsd.mc.player ?: return result
        val main = player.inventory.nonEquipmentItems
        for (index in 0 until minOf(main.size, MAIN_SLOTS)) {
            val stack = main[index]
            if (stack.isEmpty) continue
            val id = skyblockId(stack) ?: continue
            if (result.containsKey(id)) result[id] = result.getValue(id) + stack.count
        }
        return result
    }

    /**
     * Skyblock identity, first match wins (spec §Inventory scan):
     * `custom_data.id` → `item_name`/`custom_name` translate key → legacy `ExtraAttributes.id` →
     * vanilla registry id. Returns `null` only when even the registry has no id (never in practice).
     */
    fun skyblockId(stack: ItemStack): String? {
        val customData = stack.get(DataComponents.CUSTOM_DATA)?.copyTag()

        customData?.let { data ->
            idFrom(data.getString("id"))?.let { return it }
        }

        translateId(stack)?.let { return it }

        customData?.let { data ->
            data.getCompound("ExtraAttributes").orElse(null)?.let { legacy ->
                idFrom(legacy.getString("id"))?.let { return it }
            }
        }

        val registryId = BuiltInRegistries.ITEM.getKey(stack.item) ?: return null
        return SkyblockItemIds.vanillaFallback(registryId.path).ifEmpty { null }
    }

    private fun idFrom(raw: java.util.Optional<String>): String? =
        raw.orElse(null)?.let(::normalizeId)

    private fun normalizeId(raw: String): String? =
        SkyblockItemIds.normalize(raw).ifEmpty { null }

    /** Tries `item_name` first and `custom_name` second; only `skyblock:` keys identify an item. */
    private fun translateId(stack: ItemStack): String? {
        for (type in listOf(DataComponents.ITEM_NAME, DataComponents.CUSTOM_NAME)) {
            val contents = stack.get(type)?.contents as? TranslatableContents ?: continue
            SkyblockItemIds.fromTranslateKey(contents.key)?.let { return it }
        }
        return null
    }
}
