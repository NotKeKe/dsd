package com.notkeke.dsd.parity

import com.notkeke.dsd.stats.DungeonClass
import com.notkeke.dsd.stats.FloorRecord
import com.notkeke.dsd.stats.LevelProgress
import com.notkeke.dsd.stats.ParseResult
import com.notkeke.dsd.stats.PlayerDungeonStats
import com.notkeke.dsd.stats.ProfileParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Golden parity tests for `/v2/skyblock/profiles` parsing (`docs/spec/stats.md` §2–§3, §7).
 *
 * Fixtures are entirely fake (`src/test/resources/fixtures`), player `ParityTester`,
 * undashed UUID `3f2a1c0b9d8e4f7a6b5c4d3e2f1a0b9c`, fake key `TEST-KEY-0000` in the request header only.
 */
class ProfileParserParityTest {

    private val uuid = "3f2a1c0b9d8e4f7a6b5c4d3e2f1a0b9c"
    private val name = "ParityTester"

    private fun fixture(file: String): String =
        javaClass.getResource("/fixtures/$file")!!.readText()

    private fun parse(json: String): ParseResult<PlayerDungeonStats> =
        ProfileParser.parse(json, uuid, name)

    @Suppress("UNCHECKED_CAST")
    private fun success(json: String): PlayerDungeonStats {
        val result = parse(json)
        assertTrue(result is ParseResult.Success, "expected success, got $result")
        return (result as ParseResult.Success<PlayerDungeonStats>).value
    }

    private fun failure(json: String): String {
        val result = parse(json)
        assertTrue(result is ParseResult.Failure, "expected failure, got $result")
        return (result as ParseResult.Failure).message
    }

    // ------------------------------------------------------------- selection

    @Test
    fun `the selected profile wins over array order`() {
        // The fixture puts the *unselected* profile first (Zucchini, cata 0) and the selected one second.
        val stats = success(fixture("hypixel-profiles.json"))

        assertEquals(LevelProgress(50, 50.5), stats.catacombs)
        assertEquals(1_234L, stats.secrets)
        assertEquals(1_234L, stats.magicalPower)
    }

    @Test
    fun `the member is keyed by the undashed uuid`() {
        val stats = success(fixture("hypixel-profiles.json"))

        assertEquals(name, stats.name)
        assertEquals(LevelProgress(50, 50.5), stats.catacombs)
    }

    @Test
    fun `a profile without the member falls back to one that has it`() {
        val json = """
            {
              "success": true,
              "profiles": [
                { "selected": true, "members": {} },
                { "selected": false, "members": { "$uuid": {
                    "dungeons": { "dungeon_types": { "catacombs": { "experience": 668640 } } } } } }
              ]
            }
        """.trimIndent()

        val stats = success(json)

        assertEquals(LevelProgress(25, 25.0), stats.catacombs)
    }

    // -------------------------------------------------------------- failures

    @Test
    fun `an empty profiles array is no profile data`() {
        assertEquals(
            "No profile data for $name",
            failure("""{"success": true, "profiles": []}"""),
        )
    }

    @Test
    fun `a profile missing the member is no profile data`() {
        val json = """{"success": true, "profiles": [{"selected": true, "members": {"deadbeef": {}}}]}"""

        assertEquals("No profile data for $name", failure(json))
    }

    @Test
    fun `a member without dungeons is no dungeon data`() {
        val json = """
            {"success": true, "profiles": [{"selected": true, "members": {"$uuid": {}}}]}
        """.trimIndent()

        assertEquals("No dungeon data for $name", failure(json))
    }

    @Test
    fun `a success false body is an error and carries hypixel's cause`() {
        // docs/spec/stats.md §2: a 200 body with success:false is an error, not an empty profile list.
        assertEquals(
            "Hypixel API error: 200 (Invalid API key)",
            failure(fixture("hypixel-error.json")),
        )
    }

    @Test
    fun `malformed json is reported as a processing error`() {
        val message = failure(fixture("hypixel-malformed.json"))

        assertTrue(message.startsWith("Error processing $name: "), "wrong prefix: $message")
    }

    @Test
    fun `a json value that is not an object is a processing error`() {
        assertTrue(failure("[]").startsWith("Error processing $name: "))
        assertTrue(failure("not json at all").startsWith("Error processing $name: "))
    }

    // ---------------------------------------------------------------- floors

    @Test
    fun `normal floors use the canonical label order`() {
        val stats = success(fixture("hypixel-profiles.json"))

        assertEquals(listOf("E", "F1", "F2", "F3", "F4", "F5", "F6", "F7"), FloorRecord.NORMAL_LABELS)
        assertEquals(8, stats.normalFloors.size)
        // key "1" = F1: fastest_time_s / fastest_time_s_plus / fastest_time.
        assertEquals(FloorRecord(s = 95_000, sPlus = 96_000, comp = 94_000), stats.normalFloors[1])
        // key "2" has no S time -> that column stays null.
        assertEquals(FloorRecord(s = 236_000, sPlus = null, comp = 231_000), stats.normalFloors[2])
        // key "7" has COMP and S+ but no S time.
        assertEquals(FloorRecord(s = null, sPlus = 640_000, comp = 612_000), stats.normalFloors[7])
    }

    @Test
    fun `master floors are shifted by one and use the master labels`() {
        val stats = success(fixture("hypixel-profiles.json"))

        assertEquals(listOf("M1", "M2", "M3", "M4", "M5", "M6", "M7"), FloorRecord.MASTER_LABELS)
        assertEquals(7, stats.masterFloors.size)
        // key "1" is M1 (index n-1), NOT M2.
        assertEquals(FloorRecord(s = 318_000, sPlus = 322_000, comp = 312_000), stats.masterFloors[0])
        assertEquals(FloorRecord(comp = 498_000), stats.masterFloors[1])
    }

    @Test
    fun `the best key is ignored`() {
        val stats = success(fixture("hypixel-profiles.json"))

        // catacombs.best."1" = 71,000 but that must never become a floor time.
        assertEquals(94_000L, stats.normalFloors[1].comp)
        assertEquals(95_000L, stats.normalFloors[1].s)
        assertTrue(stats.normalFloors.none { it.comp == 71_000L })
    }

    // --------------------------------------------------------------- classes

    @Test
    fun `every class level is parsed through the xp table`() {
        val stats = success(fixture("hypixel-profiles.json"))

        assertEquals(LevelProgress(56, 56.26), stats.classes[DungeonClass.ARCHER])
        assertEquals(LevelProgress(25, 25.5), stats.classes[DungeonClass.BERSERK])
        assertEquals(LevelProgress(30, 30.25), stats.classes[DungeonClass.HEALER])
        assertEquals(LevelProgress(40, 40.5), stats.classes[DungeonClass.MAGE])
        assertEquals(LevelProgress(50, 50.5), stats.classes[DungeonClass.TANK])
    }

    @Test
    fun `runs are the sum of milestone completions without the total key`() {
        val stats = success(fixture("hypixel-profiles.json"))

        // 42 + 30 + 18 (normal) + 12 + 7 (master); the "total" keys must not be added.
        assertEquals(109L, stats.totalRuns)
    }

    // ------------------------------------------------------------ raw payload

    @Test
    fun `raw armor and item payloads are handed to the minecraft layer undecoded`() {
        val stats = success(fixture("hypixel-profiles.json"))

        val armorPayload = stats.armorPayload
        assertNotNull(armorPayload, "the armour base64 must be passed through for mc/ to decode")
        // gzip magic in base64; parity only pins that it is still the compressed NBT blob.
        assertTrue(armorPayload!!.startsWith("H4sI"))
        assertTrue(stats.itemPayloads.isNotEmpty())
        assertTrue(stats.itemPayloads.all { it.startsWith("H4sI") })
    }

    @Test
    fun `pets are reported by type regardless of rarity or level`() {
        val stats = success(fixture("hypixel-profiles.json"))

        assertEquals(
            listOf("spirit", "ender_dragon", "golden_dragon"),
            stats.pets.map { it.lowercase() },
        )
    }
}
