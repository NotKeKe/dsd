package com.notkeke.dsd.stats

/**
 * Plain data model for one player's dungeon stats.
 *
 * Everything here is Minecraft-agnostic: the `mc/` adapters turn game/NBT state into these types and
 * the formatter turns them into chat lines. [PlayerDungeonStats.armorPayload] /
 * [PlayerDungeonStats.itemPayloads] are the raw base64+gzip NBT blobs from the Hypixel profile;
 * `mc/McContainerScan` decodes them, because only that layer may touch Minecraft's NBT classes.
 */

/**
 * Result of a parse or lookup. [Failure.message] is the exact DSD user-facing text **without** the
 * `DSD (StatsDisplay)> ` prefix, which the chat adapter adds.
 */
sealed interface ParseResult<out T> {

    data class Success<T>(val value: T) : ParseResult<T>

    data class Failure(val message: String) : ParseResult<Nothing>
}

/** The five dungeon classes, in DSD's display order. */
enum class DungeonClass {
    ARCHER,
    BERSERK,
    HEALER,
    MAGE,
    TANK,
}

/** One class level: the integer level plus the progress towards the next one. */
data class ClassProgress(val dungeonClass: DungeonClass, val progress: LevelProgress)

/**
 * One floor's personal bests, in milliseconds (S = `fastest_time_s`, S+ = `fastest_time_s_plus`,
 * COMP = `fastest_time`).
 *
 * Records carry no floor name: [PlayerDungeonStats.normalFloors] and
 * [PlayerDungeonStats.masterFloors] are canonical fixed-order lists, so the index is the floor. See
 * [NORMAL_LABELS] / [MASTER_LABELS].
 */
data class FloorRecord(
    val s: Long? = null,
    val sPlus: Long? = null,
    val comp: Long? = null,
) {
    val hasData: Boolean get() = s != null || sPlus != null || comp != null

    companion object {
        /** Hover row names for `normalFloors`, index 0..7 (catacombs key `0` is the Entrance). */
        val NORMAL_LABELS: List<String> = listOf("E", "F1", "F2", "F3", "F4", "F5", "F6", "F7")

        /** Hover row names for `masterFloors`, index 0..6. */
        val MASTER_LABELS: List<String> = listOf("M1", "M2", "M3", "M4", "M5", "M6", "M7")

        /** A full-size, all-empty normal floor list (E + F1..F7). */
        fun emptyNormal(): List<FloorRecord> = List(NORMAL_LABELS.size) { FloorRecord() }

        /** A full-size, all-empty master floor list (M1..M7). */
        fun emptyMaster(): List<FloorRecord> = List(MASTER_LABELS.size) { FloorRecord() }
    }
}

/**
 * One armour slot as it is shown in the tooltip. Empty slots have a blank [name] and no [lore];
 * [lore] holds only the lines [ArmorLoreFilter] kept, still `§`-coded (rendered via `LegacyText`).
 */
data class ArmorSlot(
    val name: String = "",
    val lore: List<String> = emptyList(),
) {
    val isPresent: Boolean get() = name.isNotBlank()

    companion object {
        /** Four empty slots, i.e. "nothing equipped" (display order: helmet .. boots). */
        val NONE: List<ArmorSlot> = List(4) { ArmorSlot() }
    }
}

/**
 * One item found by the container scan. [skyblockId] is the upper-cased `tag.ExtraAttributes.id`
 * (`null` when the item has none); [abilityScroll] is true when the item carries an `ability_scroll`
 * key, which is how DSD identifies a Wither Blade variant.
 */
data class ScannedItem(
    val skyblockId: String?,
    val abilityScroll: Boolean = false,
)

/** One owned entry and how many copies the scan found (`Terminator × 2`). */
data class OwnedEntry(val label: String, val count: Int)

/** The owned/missing projection of the nine-item "dungeon kit" table, in table order. */
data class ItemCounts(
    val owned: List<OwnedEntry> = emptyList(),
    val missing: List<String> = emptyList(),
) {
    /** `Owned: ✔ <count>` counts distinct entries, not copies. */
    val distinctOwned: Int get() = owned.size

    companion object {
        val EMPTY: ItemCounts = ItemCounts()
    }
}

/** Everything the eight-line display (seven data lines plus the closing dash rule) needs for one
 *  player, already decoded. */
data class PlayerDungeonStats(
    val name: String,
    val catacombs: LevelProgress,
    val secrets: Long,
    val totalRuns: Long,
    val classes: Map<DungeonClass, LevelProgress> = emptyMap(),
    val magicalPower: Long = 0L,
    /** Canonical order, see [FloorRecord.NORMAL_LABELS]; missing floors are all-null records. */
    val normalFloors: List<FloorRecord> = emptyList(),
    /** Canonical order, see [FloorRecord.MASTER_LABELS]; missing floors are all-null records. */
    val masterFloors: List<FloorRecord> = emptyList(),
    val armor: List<ArmorSlot> = ArmorSlot.NONE,
    val items: ItemCounts = ItemCounts.EMPTY,
    /** Pet types as reported by the API (`ENDER_DRAGON`, …); matched case-insensitively. */
    val pets: List<String> = emptyList(),
    /** `inventory.inv_armor.data`, still base64+gzip — decoded in `mc/McContainerScan`. */
    val armorPayload: String? = null,
    /** Every scannable container payload, in the order documented by the spec. */
    val itemPayloads: List<String> = emptyList(),
) {
    /** `secrets / totalRuns`, or `0.0` when there are no recorded runs. */
    val averageSecrets: Double
        get() = if (totalRuns <= 0L) 0.0 else secrets.toDouble() / totalRuns.toDouble()

    fun classProgress(dungeonClass: DungeonClass): LevelProgress =
        classes[dungeonClass] ?: LevelProgress(0, 0.0)
}
