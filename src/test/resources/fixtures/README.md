# Test fixtures

All data here is fake. Nothing is copied from a real Hypixel API response and no real credential
appears anywhere in the repository.

* Fake player: `ParityTester`, undashed UUID `3f2a1c0b9d8e4f7a6b5c4d3e2f1a0b9c`
  (the API keys members by *undashed* UUID, which is also what the parser receives).
* Fake API key used by tests: `TEST-KEY-0000` (only in test source, never in a fixture body; the key
  travels in the `API-Key` header, not in the response).
* `hypixel-profiles.json` — `/v2/skyblock/profiles` response with two profiles. The **unselected**
  profile (`Zucchini`) comes first on purpose: selection must follow `"selected": true`, not array
  order. The selected profile (`Mango`) holds the interesting member:
  * catacombs + master catacombs with `fastest_time`, `fastest_time_s`, `fastest_time_s_plus`,
    `milestone_completions` and a `best` object that must be ignored,
  * five class XP values (`archer`, `berserk`, `healer`, `mage`, `tank`),
  * `secrets: 1234`, `accessory_bag_storage.highest_magical_power: 1234`,
  * `inventory.inv_armor.data` / `inventory.inv_contents.data` — real base64+gzip NBT (root `i`
    list) generated for these tests. The armour list is in API order (boots→helmet) and each item
    has `tag.display.Name` plus a `tag.display.Lore` list with DSD-typical stat lines, an enchant
    line and ability prose. The inventory list carries the item ids the scanner looks for, including
    two `TERMINATOR` copies and one `ability_scroll` weapon,
  * `pets_data.pets` with `SPIRIT`, `ENDER_DRAGON` and `GOLDEN_DRAGON`.
* `mojang-uuid.json` — the name→UUID lookup response for `ParityTester`.
* `hypixel-error.json` — a `{"success": false, "cause": …}` body (must be treated as an error).
* `hypixel-malformed.json` — truncated JSON (must be treated as an error, never crash).
