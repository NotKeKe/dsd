package com.notkeke.dsd.stats

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test

/**
 * Hypixel v2 `skyblock/profiles` parsing. Fixtures are synthetic (`TEST`-style ids, fake UUIDs only);
 * expectations come from `docs/spec/stats.md` §3 and the documented XP reference points in §4.
 */
class ProfileParserTest {

    private val uuidDashed = "01234567-89ab-cdef-0123-456789abcdef"

    private fun fixture(name: String): String =
        checkNotNull(javaClass.getResource("/fixtures/stats/$name")) { "missing fixture $name" }.readText()

    private fun parse(name: String): ParseResult<PlayerDungeonStats> =
        ProfileParser.parse(fixture(name), uuidDashed, displayName = "Steve")

    private fun success(result: ParseResult<PlayerDungeonStats>): PlayerDungeonStats = when (result) {
        is ParseResult.Success -> result.value
        is ParseResult.Failure -> fail<PlayerDungeonStats>("expected success but was: ${result.message}")
    }

    private fun failure(result: ParseResult<PlayerDungeonStats>): String = when (result) {
        is ParseResult.Success -> fail<String>("expected failure but was: ${result.value}")
        is ParseResult.Failure -> result.message
    }

    @Test
    fun `the selected profile wins over an earlier one`() {
        val stats = success(parse("profiles-full.json"))
        assertEquals(1234L, stats.secrets) // Papaya has 1, Mango (selected) has 1234
    }

    @Test
    fun `the member is found through the undashed uuid`() {
        val stats = success(parse("profiles-full.json"))
        assertEquals("Steve", stats.name)
        assertEquals(LevelProgress(50, 50.0), stats.catacombs)
    }

    @Test
    fun `class xp maps to levels with progress`() {
        val stats = success(parse("profiles-full.json"))
        assertEquals(LevelProgress(40, 40.0), stats.classProgress(DungeonClass.ARCHER))
        assertEquals(LevelProgress(30, 30.0), stats.classProgress(DungeonClass.BERSERK))
        assertEquals(LevelProgress(0, 0.0), stats.classProgress(DungeonClass.HEALER))
        assertEquals(LevelProgress(25, 25.0), stats.classProgress(DungeonClass.MAGE))
        assertEquals(LevelProgress(56, 56.26), stats.classProgress(DungeonClass.TANK))
    }

    @Test
    fun `runs sum every milestone completion except the total key`() {
        val stats = success(parse("profiles-full.json"))
        // catacombs 10 + 20 + 30, master 5 (both `total` keys excluded)
        assertEquals(65L, stats.totalRuns)
        assertEquals(1234.0 / 65.0, stats.averageSecrets, 1e-9)
    }

    @Test
    fun `magical power comes from the accessory bag`() {
        assertEquals(1234L, success(parse("profiles-full.json")).magicalPower)
    }

    @Test
    fun `normal floors are canonical and ignore best and out-of-range keys`() {
        val stats = success(parse("profiles-full.json"))
        assertEquals(8, stats.normalFloors.size)
        assertEquals(FloorRecord(s = 94_000, sPlus = 95_000, comp = 95_000), stats.normalFloors[0])
        assertEquals(FloorRecord(s = 95_000, sPlus = null, comp = 96_000), stats.normalFloors[1])
        assertEquals(FloorRecord(), stats.normalFloors[2])
        assertTrue(stats.normalFloors.none { it.s == 999_999L || it.s == 77_777L })
    }

    @Test
    fun `master floors start at M1 and drop key zero`() {
        val stats = success(parse("profiles-full.json"))
        assertEquals(7, stats.masterFloors.size)
        assertEquals(FloorRecord(s = 120_000), stats.masterFloors[0])
        assertTrue(stats.masterFloors.none { it.s == 55_555L || it.sPlus == 88_888L })
    }

    @Test
    fun `pets are reported raw and case-preserved`() {
        assertEquals(listOf("SPIRIT", "GOLDEN_DRAGON"), success(parse("profiles-full.json")).pets)
    }

    @Test
    fun `container payloads are collected in the documented order`() {
        val stats = success(parse("profiles-full.json"))
        assertEquals("ARMOR-B64", stats.armorPayload)
        assertEquals(
            listOf(
                "INV-B64",
                "ARMOR-B64",
                "ECHEST-B64",
                "BP0-B64",
                "BP2-B64",
                "WARDROBE-CHEST-B64",
                "WARDROBE-HELM-B64",
            ),
            stats.itemPayloads,
        )
    }

    @Test
    fun `a selected profile without the member falls back to the first profile that has it`() {
        val stats = success(parse("profiles-fallback.json"))
        assertEquals(77L, stats.secrets)
        assertEquals(LevelProgress(1, 1.0), stats.catacombs)
    }

    @Test
    fun `a 200 body with success false is an api error carrying the cause`() {
        assertEquals(
            "Hypixel API error: 200 (Invalid API key)",
            failure(parse("profiles-success-false.json")),
        )
    }

    @Test
    fun `a 200 body with success false and no cause is still an api error`() {
        assertEquals("Hypixel API error: 200", failure(parse("profiles-failure-no-cause.json")))
    }

    @Test
    fun `the real berserker key is read`() {
        val stats = success(parse("profiles-full.json"))
        assertEquals(LevelProgress(30, 30.0), stats.classProgress(DungeonClass.BERSERK))
    }

    @Test
    fun `a legacy berserk key is tolerated`() {
        val stats = success(parse("profiles-berserk-key.json"))
        assertEquals(LevelProgress(1, 1.0), stats.classProgress(DungeonClass.BERSERK))
    }

    @Test
    fun `missing member data reports the exact DSD string`() {
        assertEquals("No profile data for Steve", failure(parse("profiles-no-member.json")))
    }

    @Test
    fun `missing dungeons reports the exact DSD string`() {
        assertEquals("No dungeon data for Steve", failure(parse("profiles-no-dungeons.json")))
    }

    @Test
    fun `empty dungeons count as no dungeon data`() {
        assertEquals("No dungeon data for Steve", failure(parse("profiles-empty-dungeons.json")))
    }

    @Test
    fun `malformed json maps to the processing error`() {
        assertTrue(failure(parse("profiles-invalid.json")).startsWith("Error processing Steve: "))
    }

    @Test
    fun `absent optional sections fall back to documented defaults`() {
        val stats = success(parse("profiles-minimal.json"))
        assertEquals(0L, stats.secrets)
        assertEquals(0L, stats.totalRuns)
        assertEquals(0L, stats.magicalPower)
        assertEquals(LevelProgress(1, 1.0), stats.catacombs)
        assertEquals(8, stats.normalFloors.size)
        assertEquals(7, stats.masterFloors.size)
        assertTrue(stats.normalFloors.none { it.hasData })
        assertEquals(emptyList<String>(), stats.pets)
        assertEquals(null, stats.armorPayload)
        assertEquals(emptyList<String>(), stats.itemPayloads)
    }
}
