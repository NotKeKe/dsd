package com.notkeke.dsd.stats

/**
 * Turns a container/pet scan into the owned/missing projection of the nine-entry "dungeon kit" table.
 *
 * Order is both the table order and the display order (spec §7): Claymore, Gyro, Ice Spray, Spring
 * Boots, Terminator, Wither Blade, Spirit, EDrag, GDrag. The Wither Blade has no single item id: DSD
 * infers it from the presence of an `ability_scroll` key, which every Hyperion/Valkyrie/Scylla/Astraea
 * carries.
 */
object ItemScanner {

    /** One table row: either an exact Skyblock id, the synthetic ability-scroll row, or a pet type. */
    private sealed interface Row {
        val label: String
    }

    private data class IdRow(override val label: String, val skyblockId: String) : Row

    private data class AbilityScrollRow(override val label: String) : Row

    private data class PetRow(override val label: String, val petType: String) : Row

    private val TABLE: List<Row> = listOf(
        IdRow("Claymore", "DARK_CLAYMORE"),
        IdRow("Gyro", "GYROKINETIC_WAND"),
        IdRow("Ice Spray", "ICE_SPRAY_WAND"),
        IdRow("Spring Boots", "SPRING_BOOTS"),
        IdRow("Terminator", "TERMINATOR"),
        AbilityScrollRow("Wither Blade"),
        PetRow("Spirit", "spirit"),
        PetRow("EDrag", "ender_dragon"),
        PetRow("GDrag", "golden_dragon"),
    )

    fun count(items: List<ScannedItem>, pets: List<String>): ItemCounts {
        val itemCounts = items
            .mapNotNull { item -> item.skyblockId?.trim()?.takeIf { it.isNotEmpty() }?.uppercase() }
            .groupingBy { it }
            .eachCount()
        val abilityScrolls = items.count { it.abilityScroll }
        val petCounts = pets
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .groupingBy { it }
            .eachCount()

        val owned = TABLE.mapNotNull { row ->
            val count = when (row) {
                is IdRow -> itemCounts[row.skyblockId] ?: 0
                is AbilityScrollRow -> abilityScrolls
                is PetRow -> petCounts[row.petType] ?: 0
            }
            if (count > 0) OwnedEntry(row.label, count) else null
        }
        val ownedLabels = owned.mapTo(HashSet()) { it.label }
        val missing = TABLE.map { it.label }.filterNot(ownedLabels::contains)
        return ItemCounts(owned = owned, missing = missing)
    }
}
