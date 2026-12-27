# Port spec — AutoFill and Block list

## AutoFill (DSD `src/auto_fill`)

### Rules
```jsonc
{ "itemId": "ENDER_PEARL", "targetCount": 16, "trigger": "Starting in 3 seconds.", "enabled": true }
```
* `itemId` is normalised to upper case, no default rules.
* `targetCount >= 1`; `trigger` must be non-empty.
* Rules are ordered by insertion; that order is the display order and is persisted.
* No rule reload semantics (the config object is the single source of truth).

### Trigger matching (`autofill.matchMode`)
* `EXACT` (default, DSD semantics): the normalised chat text equals the trigger after trimming.
* `CONTAINS`: the trigger appears anywhere in the normalised text.
* Matching is case-sensitive and has no wildcards/regex.
* Every chat line is examined (system chat and player chat), not only party-finder lines.

### Inventory scan
* Main inventory only: 36 slots (hotbar + main), armour/offhand/ender chest excluded.
* Identity resolution, first match wins:
  1. Skyblock id from `custom_data.id` (`skyblock:XXX` stripped, upper-cased),
  2. `item_name`/`custom_name` translate key starting with `skyblock:`,
  3. legacy `ExtraAttributes.id`,
  4. fallback: vanilla registry id (`ENDER_PEARL` → `minecraft:ender_pearl`).
* Stacks count by their stack size.

### Refill
```
if current < target:
    send "/gfs <ITEM_ID> <target - current>"
    print "DSD (AutoFill)> <ITEM_ID>: <current>/<target>, gfs <ITEM_ID> <need>"
```
* Multiple rules may fire for one message; disabled rules and satisfied rules are skipped.
* `autofill.commandDelayMs` (default 100) between two `/gfs` commands in the same message.
* Serialise handling of one chat line (a lock) so a duplicate event cannot double-send.
* Inventory read failure: skip that rule, log, no chat error.
* No cooldown beyond the above; repeated identical chat lines trigger again (DSD behaviour).

## Block list (DSD `src/user_block`)

### Entries
```jsonc
{ "uuid": "…", "name": "steve", "reason": "", "addedAt": "2026-11-25T10:32:09Z" }
```
* `name` stored lower-case; add is upsert by uuid; display keeps insertion order.
* Adding resolves the UUID through Mojang (same client as stats, cached).
* Removal accepts a name or a UUID (fixes DSD's "renamed player cannot be removed" bug).

### Enforcement
`block.kickMode` has three values (schema v5). On a party-finder join (`PartyFinderJoin` event):

* `OFF` (default): do nothing at all. Return before any UUID lookup, network request or block-list
  lookup, and send no chat message or kick. A schema-v4 `block.autoKick` boolean migrates to `AUTO`
  when true and `OFF` when false or missing.
* `MANUAL`: resolve the joiner's UUID (cached) and look them up in the live block list. If listed,
  * if `block.sendKickLine`, send the same party-chat kick line as `AUTO` (honouring
    `block.informReason`);
  * print in the client's chat (never party chat) a notice whose plain text is exactly:
  `DSD(Block list)> <name> is in your block list. See reason. Click HERE to kick user.`
    * `reason` is hoverable: its tooltip shows `Reason: <stored reason, or "You are on the block list">`
      and `Added at <yyyy-MM-dd HH:mm UTC+0000>`.
    * `HERE` is clickable and runs `/party kick <name>`. Manual mode never kicks until `HERE` is
      clicked.
* `AUTO`: the original behaviour:
  1. Resolve the joiner's UUID (cached).
  2. If not on the list → do nothing.
  3. If `block.sendKickLine`, send party chat (the same line applies in `MANUAL`):
     `/pc Kicking <name>, reason: "<reason | "You are on the block list"> (added at <yyyy-MM-dd HH:mm UTC+0000>)"`
     using the stored reason when non-empty and `block.informReason`, otherwise the default.
     The timestamp is UTC and rendered exactly like DSD's Python `strftime("%Y-%m-%d %H:%M %Z%z")` on a
     UTC datetime, i.e. `2026-11-25 10:32 UTC+0000` (zone name then numeric offset, no space between).
  4. Wait 5 ticks, then `/party kick <name>`.

In both active modes `<name>` is the joiner's display name from the join event. Never kick or warn
about the local player. A Mojang failure means "not blocked" (log only).

Blocking does not affect stats display, leap or auto-fill (DSD ran both hooks; keep that).

## Public API (pure)

```kotlin
object TriggerMatcher { fun matches(rule: AutofillRule, chatText: String, mode: MatchMode): Boolean }
object AutofillPlanner { fun plan(rules: List<AutofillRule>, counts: Map<String, Int>): List<Refill> }
class BlockList(entries: MutableList<BlockEntry>) {          // the config's own list, mutated in place
    fun add(uuid: String, name: String, reason: String, addedAt: String)
    fun remove(nameOrUuid: String): Boolean
    fun find(byName: String = "", byUuid: String = ""): BlockEntry?   // one method, two named params
    val entries: List<BlockEntry>
}
// No channel prefix: the service wraps it into "/pc …" / plain chat.
object KickLine { fun text(name: String, reason: String?, informReason: Boolean, addedAt: Instant): String }
```

Kotlin cannot overload two `find(String)` functions, so `find` exposes `byName` / `byUuid` named
parameters (both default to empty; at most one is meaningful).
