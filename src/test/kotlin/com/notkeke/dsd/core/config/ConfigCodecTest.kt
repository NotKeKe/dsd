package com.notkeke.dsd.core.config

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ConfigCodecTest {

    @Test
    fun `empty json yields documented defaults`() {
        val config = ConfigCodec.decode("")

        assertEquals(DsdConfig.CURRENT_SCHEMA, config.schemaVersion)
        assertEquals("", config.api.key)
        assertEquals(180, config.api.cacheTtlSeconds)
        assertTrue(config.stats.onPartyFinderJoin)
        assertEquals(BlockKickMode.OFF, config.block.kickMode)
        assertTrue(config.block.entries.isEmpty())
        assertTrue(config.leap.enabled)
        assertEquals("Leaped to {name}", config.leap.template)
        assertEquals(LeapChannel.PARTY, config.leap.channel)
        assertEquals(LeapSorting.ODIN, config.leap.sorting)
        assertEquals(1.0f, config.leap.scale)
        assertEquals(LeapCardBackground.NONE, config.leap.cardBackground)
        assertEquals(LeapPreviewBackdrop.CLEAN, config.leap.previewBackdrop)
        assertEquals(false, config.leap.onlyClass)
        assertTrue(config.leap.customOrder.isEmpty())
        assertEquals(MatchMode.EXACT, config.autofill.matchMode)
        assertEquals(100, config.autofill.commandDelayMs)
        assertTrue(config.qol.lagDetector.enabled)
        assertEquals(18.0f, config.qol.lagDetector.thresholdTps)
        assertEquals(1.0f, config.qol.lagDetector.durationSeconds)
        assertEquals(5, config.qol.lagDetector.resendSeconds)
    }

    @Test
    fun `the leap master switch persists and defaults to on`() {
        assertFalse(ConfigCodec.decode("""{"leap":{"enabled":false}}""").leap.enabled)

        // A config written before the switch existed must keep the leap menu on.
        assertTrue(ConfigCodec.decode("""{"leap":{"template":"x {name}"}}""").leap.enabled)

        // A non-boolean value is a corrupt document, not "on": the codec keeps the default instead.
        assertTrue(ConfigCodec.decode("""{"leap":{"enabled":1}}""").leap.enabled)
        assertTrue(ConfigCodec.decode("""{"leap":{"enabled":"yes"}}""").leap.enabled)

        val off = DsdConfig(leap = LeapConfig(enabled = false))
        assertFalse(ConfigCodec.decode(ConfigCodec.encode(off)).leap.enabled)
    }

    @Test
    fun `round trip preserves every documented value`() {
        val original = DsdConfig(
            api = ApiConfig(key = "TEST-KEY-0000", cacheTtlSeconds = 60),
            stats = StatsConfig(onPartyFinderJoin = false, showArmorHover = false),
            block = BlockConfig(
                entries = mutableListOf(BlockEntry("uuid-1", "steve", "no carries", "2026-11-25T10:32:09Z")),
                kickMode = BlockKickMode.MANUAL,
                sendKickLine = false,
            ),
            leap = LeapConfig(
                template = "Leaping to {name}!",
                channel = LeapChannel.CHAT,
                sendOnClick = false,
                sorting = LeapSorting.CUSTOM,
                customOrder = mutableListOf("archer", "healer", "mage", "tank"),
                keybindMode = LeapKeybindMode.CLASS,
                scale = 0.8f,
                cardBackground = LeapCardBackground.CLASS_COLOR,
                previewBackdrop = LeapPreviewBackdrop.DIM,
                onlyClass = true,
            ),
            autofill = AutofillConfig(
                rules = mutableListOf(AutofillRule("ENDER_PEARL", 16, "Starting in 3 seconds.", false)),
                matchMode = MatchMode.CONTAINS,
                commandDelayMs = 250,
            ),
            qol = QolConfig(
                LagDetectorConfig(
                    enabled = false,
                    thresholdTps = 15.5f,
                    durationSeconds = 2.5f,
                    resendSeconds = 12,
                ),
            ),
            ui = UiConfig(openKey = "key.keyboard.g"),
        )

        val decoded = ConfigCodec.decode(ConfigCodec.encode(original))

        assertEquals(original, decoded)
    }

    @Test
    fun `a v3 document with the removed background booleans keeps its panel`() {
        // The old pair maps one-to-one onto the enum; losing it on upgrade would be a silent regression.
        val cases = mapOf(
            "{}" to LeapCardBackground.NONE,
            """{"drawBackground":false,"colorStyle":false}""" to LeapCardBackground.NONE,
            """{"drawBackground":false,"colorStyle":true}""" to LeapCardBackground.NONE,
            """{"drawBackground":true,"colorStyle":false}""" to LeapCardBackground.DARK,
            """{"drawBackground":true,"colorStyle":true}""" to LeapCardBackground.CLASS_COLOR,
        )

        cases.forEach { (leap, expected) ->
            val config = ConfigCodec.decode("""{"schemaVersion":3,"leap":$leap}""")
            assertEquals(expected, config.leap.cardBackground, "v3 leap=$leap")
            assertEquals(DsdConfig.CURRENT_SCHEMA, config.schemaVersion)
        }
    }

    @Test
    fun `a v3 document is rewritten without the removed booleans`() {
        val decoded = ConfigCodec.decode("""{"schemaVersion":3,"leap":{"drawBackground":true,"colorStyle":true}}""")
        val saved = ConfigCodec.encode(decoded)

        assertFalse(saved.contains("drawBackground"), saved)
        assertFalse(saved.contains("colorStyle"), saved)
        assertTrue(saved.contains("\"cardBackground\": \"CLASS_COLOR\""), saved)
    }

    @Test
    fun `the card background enum round trips and rejects unknown names`() {
        val config = DsdConfig(leap = LeapConfig(cardBackground = LeapCardBackground.CLASS_COLOR))
        assertEquals(LeapCardBackground.CLASS_COLOR, ConfigCodec.decode(ConfigCodec.encode(config)).leap.cardBackground)

        val bogus = ConfigCodec.decode("""{"leap":{"cardBackground":"RAINBOW"}}""")
        assertEquals(LeapCardBackground.NONE, bogus.leap.cardBackground)
    }

    @Test
    fun `the preview backdrop round trips and rejects unknown names`() {
        val config = DsdConfig(leap = LeapConfig(previewBackdrop = LeapPreviewBackdrop.DIM))
        assertEquals(LeapPreviewBackdrop.DIM, ConfigCodec.decode(ConfigCodec.encode(config)).leap.previewBackdrop)

        // A config written before the field existed must stay clean rather than blurry.
        val missing = ConfigCodec.decode("""{"leap":{"cardBackground":"DARK"}}""")
        assertEquals(LeapPreviewBackdrop.CLEAN, missing.leap.previewBackdrop)

        val bogus = ConfigCodec.decode("""{"leap":{"previewBackdrop":"FROSTED"}}""")
        assertEquals(LeapPreviewBackdrop.CLEAN, bogus.leap.previewBackdrop)
    }

    @Test
    fun `unknown keys are ignored`() {
        val json = """{"api":{"key":"k","nope":true},"somethingElse":{"a":1},"schemaVersion":1}"""
        val config = ConfigCodec.decode(json)
        assertEquals("k", config.api.key)
        assertEquals(180, config.api.cacheTtlSeconds)
    }

    @Test
    fun `missing sections and missing fields fall back to defaults`() {
        val json = """{"api":{"cacheTtlSeconds":30},"leap":{"template":"x {name}"}}"""
        val config = ConfigCodec.decode(json)
        assertEquals("", config.api.key)
        assertEquals(30, config.api.cacheTtlSeconds)
        assertEquals("x {name}", config.leap.template)
        assertEquals(LeapChannel.PARTY, config.leap.channel)
        assertTrue(config.stats.onPartyFinderJoin)
    }

    @Test
    fun `wrong types fall back to defaults instead of throwing`() {
        val json = """{"api":{"key":123,"cacheTtlSeconds":"often"},"leap":{"scale":"big"}}"""
        val config = ConfigCodec.decode(json)
        assertEquals("", config.api.key)
        assertEquals(180, config.api.cacheTtlSeconds)
        assertEquals(1.0f, config.leap.scale)
    }

    @Test
    fun `invalid enum names fall back to defaults`() {
        val json = """{"block":{"kickMode":"SHOUT"},"leap":{"channel":"SHOUT","sorting":"RANDOM"},"autofill":{"matchMode":"FUZZY"}}"""
        val config = ConfigCodec.decode(json)
        assertEquals(BlockKickMode.OFF, config.block.kickMode)
        assertEquals(LeapChannel.PARTY, config.leap.channel)
        assertEquals(LeapSorting.ODIN, config.leap.sorting)
        assertEquals(MatchMode.EXACT, config.autofill.matchMode)
    }

    @Test
    fun `legacy documents without a schema version are migrated to the current schema`() {
        val config = ConfigCodec.decode("""{"api":{"key":"LEGACY-KEY"}}""")
        assertEquals(DsdConfig.CURRENT_SCHEMA, config.schemaVersion)
        assertEquals("LEGACY-KEY", config.api.key)
    }

    @Test
    fun `schema 4 autoKick boolean migrates to the three-way kick mode`() {
        assertEquals(
            BlockKickMode.AUTO,
            ConfigCodec.decode("""{"schemaVersion":4,"block":{"autoKick":true}}""").block.kickMode,
        )
        assertEquals(
            BlockKickMode.OFF,
            ConfigCodec.decode("""{"schemaVersion":4,"block":{"autoKick":false}}""").block.kickMode,
        )
        assertEquals(
            BlockKickMode.OFF,
            ConfigCodec.decode("""{"schemaVersion":4,"block":{}}""").block.kickMode,
        )
    }

    @Test
    fun `the three-way kick mode is decoded from the new field`() {
        assertEquals(
            BlockKickMode.MANUAL,
            ConfigCodec.decode("""{"schemaVersion":5,"block":{"kickMode":"MANUAL"}}""").block.kickMode,
        )
        assertEquals(
            BlockKickMode.AUTO,
            ConfigCodec.decode("""{"schemaVersion":5,"block":{"kickMode":"AUTO"}}""").block.kickMode,
        )
    }

    @Test
    fun `newer schema versions still decode known fields`() {
        val config = ConfigCodec.decode("""{"schemaVersion":99,"api":{"key":"FUTURE-KEY"}}""")
        assertEquals("FUTURE-KEY", config.api.key)
        assertEquals(DsdConfig.CURRENT_SCHEMA, config.schemaVersion)
    }

    @Test
    fun `lists round trip in order, including empty lists`() {
        val config = DsdConfig(
            autofill = AutofillConfig(
                rules = mutableListOf(
                    AutofillRule("ENDER_PEARL", 16, "one", true),
                    AutofillRule("SUPERBOOM_TNT", 4, "two", true),
                ),
            ),
        )
        val decoded = ConfigCodec.decode(ConfigCodec.encode(config))
        assertEquals(listOf("ENDER_PEARL", "SUPERBOOM_TNT"), decoded.autofill.rules.map { it.itemId })
        assertEquals("one", decoded.autofill.rules[0].trigger)

        val empty = ConfigCodec.decode("""{"block":{"entries":[]}}""")
        assertTrue(empty.block.entries.isEmpty())
    }

    @Test
    fun `garbage that is not json yields defaults`() {
        assertEquals(DsdConfig(), ConfigCodec.decode("not json at all"))
        assertEquals(DsdConfig(), ConfigCodec.decode("[]"))
        assertEquals(DsdConfig(), ConfigCodec.decode("null"))
    }

    @Test
    fun `older configs default the lag detector to on with the requested thresholds`() {
        val decoded = ConfigCodec.decode("""{"schemaVersion":5,"api":{"key":"TEST-KEY-0000"}}""")

        assertTrue(decoded.qol.lagDetector.enabled)
        assertEquals(18.0f, decoded.qol.lagDetector.thresholdTps)
        assertEquals(1.0f, decoded.qol.lagDetector.durationSeconds)
        assertEquals(5, decoded.qol.lagDetector.resendSeconds)
    }

    @Test
    fun `wrong lag detector setting types fall back to defaults`() {
        val decoded = ConfigCodec.decode(
            """{"qol":{"lagDetector":{"enabled":"yes","thresholdTps":"low","durationSeconds":true,"resendSeconds":"often"}}}""",
        )

        assertEquals(LagDetectorConfig(), decoded.qol.lagDetector)
    }
}
