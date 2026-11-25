# Port spec — shared data types

Authoritative shapes for the pure layer. Parity tests are written against these declarations; if an
implementation needs a different shape, the lead amends this file first.

Already real, in `src/main/kotlin/com/notkeke/dsd/core/config/DsdConfig.kt`:

```kotlin
data class ApiConfig(var key: String = "", var cacheTtlSeconds: Int = 180)
data class StatsConfig(var onPartyFinderJoin: Boolean = true, var showArmorHover: Boolean = true,
                       var showFloorHover: Boolean = true, var showOwnedHover: Boolean = true)
data class BlockEntry(var uuid: String = "", var name: String = "", var reason: String = "", var addedAt: String = "")
data class BlockConfig(var entries: MutableList<BlockEntry>, var autoKick: Boolean = false,
                       var sendKickLine: Boolean = true, var informReason: Boolean = true)
enum class LeapChannel { PARTY, CHAT }
enum class LeapSorting { ODIN, CLASS, NAME, CUSTOM, NONE }
enum class LeapKeybindMode { CORNERS, CLASS }
enum class MatchMode { EXACT, CONTAINS }
data class LeapConfig(var template: String = "Leaped to {name}", var channel: LeapChannel = LeapChannel.PARTY,
                      var sendOnClick: Boolean = true, var sorting: LeapSorting = LeapSorting.ODIN,
                      var customOrder: MutableList<String> = mutableListOf(),
                      var keybindMode: LeapKeybindMode = LeapKeybindMode.CORNERS, var scale: Float = 1.0f,
                      var colorStyle: Boolean = false, var announceOnManualLeap: Boolean = false,
                      var onlyClass: Boolean = false)
data class AutofillRule(var itemId: String = "", var targetCount: Int = 1, var trigger: String = "", var enabled: Boolean = true)
data class AutofillConfig(var rules: MutableList<AutofillRule>, var matchMode: MatchMode = MatchMode.EXACT,
                          var commandDelayMs: Int = 100)
data class UiConfig(var openKey: String = "key.keyboard.right.shift", var debugSampleStats: Boolean = false)
```

Config access: `ConfigStore.config: DsdConfig` (read), `ConfigStore.update { … }`, `markDirty()`,
`flushIfDirty()`, `saveNow()`, `isDirty`.

Fixed feature types:

```kotlin
// stats
data class LevelProgress(val level: Int, val withProgress: Double)
sealed interface ParseResult<out T> {
    data class Success<T>(val value: T) : ParseResult<T>
    data class Failure(val message: String) : ParseResult<Nothing>  // DSD user-facing text, no prefix
}
data class ScannedItem(val skyblockId: String?, val abilityScroll: Boolean)
data class ArmorSlot(val name: String, val lore: List<String>)      // display order: helmet .. boots
data class FloorRecord(val s: Long?, val sPlus: Long?, val comp: Long?)   // milliseconds
object ArmorLoreFilter { fun keep(line: String): Boolean }

// leap
enum class DungeonClass { ARCHER, BERSERK, HEALER, MAGE, TANK, EMPTY }
data class DungeonPlayer(val name: String, val clazz: DungeonClass, val level: Int, val isDead: Boolean)
object TeammateParser { fun parseTabLine(line: String): DungeonPlayer? }
object LeapSorter { fun sort(players: List<DungeonPlayer>, mode: LeapSorting, customOrder: List<String>): List<DungeonPlayer> }
object LeapTemplate { fun render(template: String, name: String): String; fun validate(template: String): Boolean }

// autofill / block
data class Refill(val itemId: String, val current: Int, val target: Int, val need: Int)
object TriggerMatcher { fun matches(rule: AutofillRule, chatText: String, mode: MatchMode): Boolean }
object AutofillPlanner { fun plan(rules: List<AutofillRule>, counts: Map<String, Int>): List<Refill> }
object KickLine { fun text(name: String, reason: String?, informReason: Boolean, addedAt: java.time.Instant): String }
```

`PlayerDungeonStats` / `ItemCounts` / `StatsFormatter.format(...)` are owned by the stats
implementation; its author publishes the final declaration, and the parity suite adapts to it. The
formatter must consume only these already-decoded inputs (no Minecraft types, no base64 decoding):
levels, secrets + average, class levels, magical power, floor records, four `ArmorSlot`s and
`ItemCounts`.
