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
     * Skyblock identity, first match wins. The precedence itself lives in pure
     * [SkyblockItemIds.resolve]; this adapter only extracts the raw strings from 26.2 components.
     */
    fun skyblockId(stack: ItemStack): String? {
        val customData = stack.get(DataComponents.CUSTOM_DATA)?.copyTag()
        return SkyblockItemIds.resolve(
            customDataId = customData?.getString("id")?.orElse(null),
            nameKey = nameKey(stack),
            legacyId = customData?.getCompound("ExtraAttributes")?.orElse(null)?.getString("id")?.orElse(null),
            registryId = BuiltInRegistries.ITEM.getKey(stack.item)?.toString(),
        )
    }

    /** First `item_name` / `custom_name` key that actually names a Skyblock item. */
    private fun nameKey(stack: ItemStack): String? {
        for (type in listOf(DataComponents.ITEM_NAME, DataComponents.CUSTOM_NAME)) {
            val key = (stack.get(type)?.contents as? TranslatableContents)?.key ?: continue
            if (SkyblockItemIds.fromTranslateKey(key) != null) return key
        }
        return null
    }
}
