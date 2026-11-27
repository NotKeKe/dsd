# Port spec — Stats display (BYOK)

Source of truth: the Python/Minescript `dungeon-stats-display` (DSD) implementation, plus the owner's
requirements. Implement this behaviour exactly unless a section says "intentional change".

The mod never reads log files: the party-finder join is a live chat line, the manual search comes from
the settings UI, and item/lore data comes from the Hypixel API JSON payload.

## 1. Trigger

Chat (system message), anchored at the start of the message text:

```
Party Finder > <name> joined the dungeon group! (<Class> Level <n>)
Party Finder > [MVP+] <name> joined the dungeon group! (<Class> Level <n>)
```

`<name>` = `[A-Za-z0-9_]{1,16}`, `<Class>` = word, `<n>` = integer.
Skip when the name is the local player. Toggle: `stats.onPartyFinderJoin`.

Manual: the Stats Display page has a name field + Search button; same pipeline, same output.

## 2. HTTP

| Step | Request |
|---|---|
| Name → UUID | `GET https://api.mojang.com/users/profiles/minecraft/{name}`; on failure `GET https://api.minecraftservices.com/minecraft/profile/lookup/name/{name}` |
| UUID → profiles | `GET https://api.hypixel.net/v2/skyblock/profiles?uuid={uuid}` with header `API-Key: <key>` |

* Timeouts: 5 s connect / 15 s request. `Accept: application/json`.
* Both UUID and profile responses are cached for `api.cacheTtlSeconds` (default 180 s), keyed
  case-insensitively; cache is in-memory and empty after restart.
* Concurrent lookups for the same UUID must issue a single request (single-flight).
* HTTP 429: show the API error with Hypixel's `cause` when present. There is **no automatic retry**
  (DSD's behaviour), so a `Retry-After` header is informational only and is not consumed; the
  implementation must never loop on a rate limit.
* A 200 response whose body is `{"success": false, "cause": "..."}` is an error, not a success.
* No API key: `DSD (StatsDisplay)> No API key set. Set it in /dsd -> API.`

## 3. Parsing

1. `profiles` array: pick the first entry with `selected == true`; if that member is absent, fall back
   to the first profile containing the member (`members` is keyed by undashed UUID).
2. No profile data → `No profile data for <name>`.
3. `dungeons` missing/empty → `No dungeon data for <name>`.
4. Any other failure → `Error processing <name>: <message>`.

## 4. Levels

```
XP_TABLE[1..50] = 50, 75, 110, 160, 230, 330, 470, 670, 950, 1340, 1890, 2665, 3760, 5260, 7380,
10300, 14400, 20000, 27600, 38000, 52500, 71500, 97000, 132000, 180000, 243000, 328000, 445000, 600000,
800000, 1065000, 1410000, 1900000, 2500000, 3300000, 4300000, 5600000, 7200000, 9200000, 12000000,
15000000, 19000000, 24000000, 30000000, 38000000, 48000000, 60000000, 75000000, 93000000, 116250000
LEVEL_CAP = 50  (beyond it, every level costs 200_000_000 XP)
```

`levelWithProgress(totalXp)` returns `(intLevel, level + progress)` rounded to 2 decimals, where
`progress = xpIntoLevel / xpNeededForNextLevel`, clamped to `[0,1]`.
Reference points: cumulative to level 25 = 668,640; 30 = 3,084,640; 40 = 51,559,640; 50 = 569,809,640.
`1,821,809,640` XP ⇒ `56.26`.

**Rendering of a level** (catacombs and every class): two decimals with trailing zeros removed, but
never fewer than one decimal digit — `56.26`, `27.7`, `49.0`, `0.0`. (DSD printed Python `str(float)`,
which behaves exactly like that.)

`formatTime(millis)`: truncate, never round: `1m34s`, `10m01s`, `59s` → `0m59s` (always `XmYYs`).

## 5. Output (8 chat lines, DSD layout)

Line 1: `---------- <name> ----------` — 10 dashes grey, name gold, 10 dashes grey.

Line 2: `Cata: <lvl> | Secrets: <secrets> (<avg>)`
* `Cata` colour: `<25` green, `<40` yellow, `<50` **gold** (DSD's "orange" is not a valid vanilla
  colour, so gold is the intentional fix), `>=50` red.
* Secrets: `1,234` grouping, yellow; average secrets = `secrets / totalRuns` with 2 decimals, aqua;
  `0.0` when there are no runs. `totalRuns` = sum of `milestone_completions` for all floors (excluding
  the `total` key) across normal + master catacombs.

Line 3: `Classes: <a>/<b>/<c>/<d>/<e> (Avg: <n>)`
* Order: archer, berserk, healer, mage, tank. Colours: red, gold, light_purple, aqua, green.
* Each value = `levelWithProgress` (progress shown), missing class = `0.0`; separator `/` dark_gray.
* `Avg` = mean of the five **integer** levels, 1 decimal, dark_aqua.

Line 4: `Floors: Normal | Master | MP: <mp>`
* `Normal` white, `Master` dark_gray, separators dark_gray, `MP: ` grey, value light_purple
  (`accessory_bag_storage.highest_magical_power`, default 0, thousands separators).

Line 5: `Armor: ⛑ | 🛡 | 👖 | 👢` — four slots, filled = aqua, empty = gray.

Line 6: `Owned: ✔ <count>` — check mark green, count white, hover on both.

Line 7: `Missing: ✖ <name> | ✖ <name>` — cross red, name white, separator grey; all owned → `None`
in dark_gray.

Line 8: `--------------------` — 20 dashes grey, closing the block like DSD's last line. It is a line
of its own: no name, no hover.

## 6. Hover payloads (multi-line tooltip)

**Floors hover** (on `Normal`):
```
Floor | S | S+ | COMP                      <- Floor grey, S white, S+ aqua, COMP green, | dark_gray
F1: 1m34s | 1m35s | 1m35s                  <- name gold, ": " dark_gray, values per column colour
```
Only floors with data are listed (ascending). A missing column inside an existing floor shows `-` in
dark_gray. No data at all → single line `No data` in dark_gray.
Data: `dungeon_types.{catacombs,master_catacombs}.fastest_time_s` (S), `.fastest_time_s_plus` (S+),
`.fastest_time` (COMP); ignore the `best` key. Normal floor key `n` → `F<n>` (`0` → `E`), master key
`n` → `M<n>` (index `n-1`); out-of-range keys are dropped defensively.

**Armor hover**: for each slot, the item display name then one line per retained lore line.
Empty slot → `None` in dark_gray. Data: `inventory.inv_armor.data` (base64 + gzip NBT) → root `i`
list; each item's `tag.display.Name` and `tag.display.Lore`. Reverse the list (API order is
boots→helmet; display is helmet→boots). Both the name and the lore lines are **legacy `§`-coded
strings**; convert them with `LegacyText` so the colours/styles survive — no span text may contain a
literal `§`.

Retained lore lines (DSD's two rules):
```python
_ARMOR_STAT_LINE_RE = r"^§7[A-Za-z][A-Za-z ']*: §[0-9a-f](?:\[|[+-]?\d)"
_ENCHANT_PART_RE    = r"^[A-Z][A-Za-z'\- ]+ [IVX]{1,4}$"
# enchant line: no ": " in it, and every ", "-separated part (formatting codes stripped) matches _ENCHANT_PART_RE
```
So `§7Defense: §a+123` is kept, `§dLegion V, §9Growth VI` is kept, ability prose is dropped.

**Owned hover** (on `✔` and the count): one line per owned entry: `✔ <name>` plus ` × N` in aqua when
count > 1. Nothing owned → `None` in dark_gray.

## 7. Owned / Missing check

Order (also the display order): Claymore, Gyro, Ice Spray, Spring Boots, Terminator, Wither Blade,
Spirit, EDrag, GDrag.

| # | Item id (exact `tag.ExtraAttributes.id`) | Label |
|---|---|---|
| 1 | `DARK_CLAYMORE` | Claymore |
| 2 | `GYROKINETIC_WAND` | Gyro |
| 3 | `ICE_SPRAY_WAND` | Ice Spray |
| 4 | `SPRING_BOOTS` | Spring Boots |
| 5 | `TERMINATOR` | Terminator |
| 6 | *synthetic*: item carries an `ability_scroll` key | Wither Blade |
| 7 | pet `type` = `spirit` | Spirit |
| 8 | pet `type` = `ender_dragon` | EDrag |
| 9 | pet `type` = `golden_dragon` | GDrag |

Scanned containers (base64 gzip NBT, root `i` list): `inventory.inv_contents.data`,
`inventory.inv_armor.data`, `inventory.ender_chest_contents.data`, every `inventory.backpack_contents.*.data`,
and `loadout.armor.*.*.data` (wardrobe sets). Do **not** scan sacks, stash, museum, personal vault.
Failed NBT decode of one container is logged and skipped, never fatal.
Duplicate copies are counted (`Terminator × 2`); `Owned` shows the number of distinct entries.

Pets: `pets_data.pets[].type`, case-insensitive, rarity/level ignored.

## 8. Error strings (exact)

```
Cannot find user <name>
Hypixel API error: <status>
Hypixel API error: <status> (<cause>)
No profile data for <name>
No dungeon data for <name>
Error processing <name>: <message>
No API key set. Set it in /dsd -> API.
```
Prefix every line with `DSD (StatsDisplay)> ` (aqua `DSD`, grey ` (StatsDisplay)`, aqua `> `).
The message body of `Searching for <name>...` (printed before the request) is **white** — the whole
body including the name, exactly like DSD. The error strings above stay **red** in this port: that is
a deliberate visibility change, so do not "fix" it back to DSD's white.

Default causes when Hypixel gives none: 401/403 `Invalid API key`, 429 `Rate limit exceeded`,
5xx `Hypixel server error`.

## 9. Public API (pure, no Minecraft imports)

```kotlin
object XpTable { fun levelWithProgress(totalXp: Long): LevelProgress }
object ProfileParser { fun parse(json: String, uuid: String): ParseResult<PlayerDungeonStats> }
object StatsFormatter { fun format(stats: PlayerDungeonStats): List<RichText> }
object ItemScanner { fun count(items: List<ScannedItem>, pets: List<String>): ItemCounts }
```
`ScannedItem(skyblockId: String?, abilityScroll: Boolean)` etc. live in `stats/` as plain data.
