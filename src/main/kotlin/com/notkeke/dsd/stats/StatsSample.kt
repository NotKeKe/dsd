package com.notkeke.dsd.stats

/**
 * Bundled sample stats block for `Debug: render sample stats`.
 *
 * Uses a synthetic Hypixel-shaped profile so the debug path exercises the real parser and formatter,
 * then attaches fake armour and loot so all three tooltips are visible. No network, ever.
 */
internal object StatsSample {

    private const val NAME = "DSD"
    private const val UUID = "00000000000000000000000000000000"

    private val PROFILE_JSON = """
        {
          "success": true,
          "profiles": [
            {
              "profile_id": "00000000-0000-0000-0000-000000000000",
              "cute_name": "Sample",
              "selected": true,
              "members": {
                "00000000000000000000000000000000": {
                  "dungeons": {
                    "secrets": 1234,
                    "dungeon_types": {
                      "catacombs": {
                        "experience": 569809640,
                        "milestone_completions": {
                          "0": 10, "1": 120, "2": 90, "3": 40, "4": 25, "5": 15, "6": 8, "7": 2
                        },
                        "fastest_time_s": { "0": 94000, "1": 95000, "2": 101000, "5": 220000 },
                        "fastest_time_s_plus": { "0": 95000, "1": 96000, "5": 200000 },
                        "fastest_time": { "0": 95000, "1": 96000, "2": 102000, "5": 230000 }
                      },
                      "master_catacombs": {
                        "experience": 0,
                        "milestone_completions": { "1": 5, "2": 3 },
                        "fastest_time_s": { "1": 120000 },
                        "fastest_time_s_plus": { "1": 118000 },
                        "fastest_time": { "1": 121000 }
                      }
                    },
                    "player_classes": {
                      "archer": { "experience": 51559640 },
                      "berserker": { "experience": 3084640 },
                      "healer": { "experience": 668640 },
                      "mage": { "experience": 569809640 },
                      "tank": { "experience": 1821809640 }
                    }
                  },
                  "accessory_bag_storage": { "highest_magical_power": 1234 },
                  "pets_data": { "pets": [ { "type": "SPIRIT" }, { "type": "ENDER_DRAGON" } ] }
                }
              }
            }
          ]
        }
    """.trimIndent()

    private val SAMPLE_ARMOR = listOf(
        ArmorSlot(
            "\u00a79Necron's Helmet",
            listOf("\u00a77Defense: \u00a7a+123", "\u00a77Health: \u00a7c+100", "\u00a7dLegion V, \u00a79Growth VI"),
        ),
        ArmorSlot("\u00a79Necron's Chestplate", listOf("\u00a77Defense: \u00a7a+456")),
        ArmorSlot("\u00a79Necron's Leggings", listOf("\u00a77Defense: \u00a7a+789")),
        ArmorSlot(),
    )

    private val SAMPLE_ITEMS = listOf(
        ScannedItem("DARK_CLAYMORE"),
        ScannedItem("TERMINATOR"),
        ScannedItem("TERMINATOR"),
        ScannedItem("HYPERION", abilityScroll = true),
    )

    fun stats(): PlayerDungeonStats {
        val base = when (val parsed = ProfileParser.parse(PROFILE_JSON, UUID, NAME)) {
            is ParseResult.Success -> parsed.value
            is ParseResult.Failure -> PlayerDungeonStats(
                name = NAME,
                catacombs = LevelProgress(50, 50.0),
                secrets = 1234,
                totalRuns = 318,
                magicalPower = 1234,
            )
        }
        return base.copy(
            armor = SAMPLE_ARMOR,
            items = ItemScanner.count(SAMPLE_ITEMS, base.pets),
        )
    }
}
