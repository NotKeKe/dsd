# Port spec — shared data types

Authoritative shapes for the pure layer. Parity tests are written against these declarations; if an
implementation needs a different shape, the lead amends this file first.

Already real, in `src/main/kotlin/com/notkeke/dsd/core/config/DsdConfig.kt`:

```kotlin
data class ApiConfig(var key: String = "", var cacheTtlSeconds: Int = 180)
data class StatsConfig(var onPartyFinderJoin: Boolean = true, var showArmorHover: Boolean = true,
                       var showFloorHover: Boolean = true, var showOwnedHover: Boolean = true)
data class BlockEntry(var uuid: String = "", var name: String = "", var reason: String = "", var addedAt: String = "")
enum class BlockKickMode { OFF, MANUAL, AUTO }
data class BlockConfig(var entries: MutableList<BlockEntry>, var kickMode: BlockKickMode = BlockKickMode.OFF,
                       var sendKickLine: Boolean = true, var informReason: Boolean = true)
enum class LeapChannel { PARTY, CHAT }
enum class LeapSorting { ODIN, CLASS, NAME, CUSTOM, NONE }
enum class LeapKeybindMode { CORNERS, CLASS }
enum class MatchMode { EXACT, CONTAINS }
enum class LeapCardBackground { NONE, DARK, CLASS_COLOR }
enum class LeapPreviewBackdrop { CLEAN, BLUR, DIM }
data class LeapConfig(var enabled: Boolean = true, var template: String = "Leaped to {name}", var channel: LeapChannel = LeapChannel.PARTY,
                      var sendOnClick: Boolean = true, var sorting: LeapSorting = LeapSorting.ODIN,
                      var customOrder: MutableList<String> = mutableListOf(),
                      var keybindMode: LeapKeybindMode = LeapKeybindMode.CORNERS, var scale: Float = 1.0f,
                      var cardBackground: LeapCardBackground = LeapCardBackground.NONE,
                      var previewBackdrop: LeapPreviewBackdrop = LeapPreviewBackdrop.CLEAN,
                      var onlyClass: Boolean = false)
data class AutofillRule(var itemId: String = "", var targetCount: Int = 1, var trigger: String = "", var enabled: Boolean = true)
data class AutofillConfig(var rules: MutableList<AutofillRule>, var matchMode: MatchMode = MatchMode.EXACT,
                          var commandDelayMs: Int = 100)
data class UiConfig(var openKey: String = "key.keyboard.right.shift")
```

Config access: `ConfigStore.config: DsdConfig` (read), `ConfigStore.update { … }`, `markDirty()`,
`flushIfDirty()`, `saveNow()`, `isDirty`.

Fixed feature types:

```kotlin
// stats — as implemented and published by coder-stats (commit-verified)
sealed interface ParseResult<out T> {
    data class Success<T>(val value: T) : ParseResult<T>
    data class Failure(val message: String) : ParseResult<Nothing>  // DSD user-facing text, no prefix
}
enum class DungeonClass { ARCHER, BERSERK, HEALER, MAGE, TANK }        // stats package (no EMPTY)
data class LevelProgress(val level: Int, val withProgress: Double)
data class ClassProgress(val dungeonClass: DungeonClass, val progress: LevelProgress)
data class FloorRecord(val s: Long? = null, val sPlus: Long? = null, val comp: Long? = null) {
    val hasData: Boolean
    companion object {
        val NORMAL_LABELS: List<String>   // E, F1..F7 (8 entries)
        val MASTER_LABELS: List<String>   // M1..M7 (7 entries)
    }
}
data class ArmorSlot(val name: String = "", val lore: List<String> = emptyList())   // helmet..boots order
data class ScannedItem(val skyblockId: String?, val abilityScroll: Boolean = false)
data class OwnedEntry(val label: String, val count: Int)
data class ItemCounts(val owned: List<OwnedEntry> = emptyList(), val missing: List<String> = emptyList()) {
    val distinctOwned: Int
}
data class PlayerDungeonStats(
    val name: String,
    val catacombs: LevelProgress,
    val secrets: Long,
    val totalRuns: Long,
    val classes: Map<DungeonClass, LevelProgress> = emptyMap(),
    val magicalPower: Long = 0L,
    val normalFloors: List<FloorRecord> = emptyList(),   // canonical order, NORMAL_LABELS
    val masterFloors: List<FloorRecord> = emptyList(),   // canonical order, MASTER_LABELS
    val armor: List<ArmorSlot> = emptyList(),
    val items: ItemCounts = ItemCounts(),
    val pets: List<String> = emptyList(),
    val armorPayload: String? = null,                    // raw base64 for mc/McContainerScan
    val itemPayloads: List<String> = emptyList(),
) {
    val averageSecrets: Double
    fun classProgress(c: DungeonClass): LevelProgress
}
object ArmorLoreFilter { fun keep(line: String): Boolean }
object StatsFormatter {
    fun format(stats: PlayerDungeonStats,
               showFloorHover: Boolean = true,
               showArmorHover: Boolean = true,
               showOwnedHover: Boolean = true): List<RichText>   // exactly 8 lines
}
object ProfileParser {
    fun parse(json: String, uuid: String, displayName: String = uuid): ParseResult<PlayerDungeonStats>
}

// leap — note: leap.DungeonClass is a separate enum that additionally has EMPTY
enum class DungeonClass { ARCHER, BERSERK, HEALER, MAGE, TANK, EMPTY }
data class DungeonPlayer(val name: String, val clazz: DungeonClass, val level: Int, val isDead: Boolean)
object TeammateParser { fun parseTabLine(line: String): DungeonPlayer? }
object LeapSorter { fun sort(players: List<DungeonPlayer>, mode: LeapSorting, customOrder: List<String>, selfClass: DungeonClass?): List<DungeonPlayer> }
object LeapTemplate { fun render(template: String, name: String): String; fun validate(template: String): Boolean }

// autofill / block
data class Refill(val itemId: String, val current: Int, val target: Int, val need: Int)
object TriggerMatcher { fun matches(rule: AutofillRule, chatText: String, mode: MatchMode): Boolean }
object AutofillPlanner { fun plan(rules: List<AutofillRule>, counts: Map<String, Int>): List<Refill> }
object KickLine { fun text(name: String, reason: String?, informReason: Boolean, addedAt: java.time.Instant): String }
object ManualKickNotice { fun build(playerName: String, entry: BlockEntry, addedAt: java.time.Instant): RichText }
sealed interface KickPlan {
    data class Auto(val message: String?, val kickCommand: String) : KickPlan
    data class Manual(val notice: RichText, val message: String?, val clickId: String, val kickCommand: String) : KickPlan
}
object AutoKickPlanner {
    fun plan(playerName: String, localPlayerName: String?, entry: BlockEntry?, mode: BlockKickMode,
             sendKickLine: Boolean, informReason: Boolean, now: java.time.Instant): KickPlan?
}
class BlockList(entries: MutableList<BlockEntry>) {          // config's list, mutated in place
    fun add(uuid: String, name: String, reason: String, addedAt: String)
    fun remove(nameOrUuid: String): Boolean
    fun find(byName: String = "", byUuid: String = ""): BlockEntry?
}
```

`PlayerDungeonStats` / `ItemCounts` / `StatsFormatter.format(...)` are owned by the stats
implementation; its author publishes the final declaration, and the parity suite adapts to it. The
formatter must consume only these already-decoded inputs (no Minecraft types, no base64 decoding):
levels, secrets + average, class levels, magical power, floor records, four `ArmorSlot`s and
`ItemCounts`.
