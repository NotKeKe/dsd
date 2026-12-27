package com.notkeke.dsd.parity

import com.notkeke.dsd.core.config.ApiConfig
import com.notkeke.dsd.core.config.AutofillConfig
import com.notkeke.dsd.core.config.AutofillRule
import com.notkeke.dsd.core.config.BlockConfig
import com.notkeke.dsd.core.config.BlockEntry
import com.notkeke.dsd.core.config.BlockKickMode
import com.notkeke.dsd.core.config.ConfigCodec
import com.notkeke.dsd.core.config.DsdConfig
import com.notkeke.dsd.core.config.LeapCardBackground
import com.notkeke.dsd.core.config.LeapChannel
import com.notkeke.dsd.core.config.LeapConfig
import com.notkeke.dsd.core.config.LeapKeybindMode
import com.notkeke.dsd.core.config.LeapPreviewBackdrop
import com.notkeke.dsd.core.config.LeapSorting
import com.notkeke.dsd.core.config.MatchMode
import com.notkeke.dsd.core.config.StatsConfig
import com.notkeke.dsd.core.config.UiConfig
import com.notkeke.dsd.core.util.Mask
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Golden parity tests for the persisted configuration documented in `docs/spec/data-types.md`
 * (schema), `docs/spec/ui.md` and the owner requirement for the API-key mask.
 *
 * All credentials are fake: `TEST-KEY-0000`.
 */
class ConfigParityTest {

    private val fakeKey = "TEST-KEY-0000"

    @Test
    fun `fresh config carries every documented default`() {
        val config = DsdConfig()

        assertEquals(DsdConfig.CURRENT_SCHEMA, config.schemaVersion)
        assertEquals("", config.api.key)
        assertEquals(180, config.api.cacheTtlSeconds)

        assertTrue(config.stats.onPartyFinderJoin, "stats print automatically on party-finder joins")
        assertTrue(config.stats.showArmorHover)
        assertTrue(config.stats.showFloorHover)
        assertTrue(config.stats.showOwnedHover)

        assertTrue(config.block.entries.isEmpty())
        assertEquals(BlockKickMode.OFF, config.block.kickMode)
        assertTrue(config.block.sendKickLine)
        assertTrue(config.block.informReason)

        assertTrue(config.leap.enabled, "the leap menu is on by default")
        assertEquals("Leaped to {name}", config.leap.template)
        assertEquals(LeapChannel.PARTY, config.leap.channel)
        assertTrue(config.leap.sendOnClick)
        assertEquals(LeapSorting.ODIN, config.leap.sorting)
        assertTrue(config.leap.customOrder.isEmpty())
        assertEquals(LeapKeybindMode.CORNERS, config.leap.keybindMode)
        assertEquals(1.0f, config.leap.scale)
        assertEquals(LeapCardBackground.NONE, config.leap.cardBackground, "no panel is drawn by default")
        assertEquals(LeapPreviewBackdrop.CLEAN, config.leap.previewBackdrop, "the preview shows the world untouched by default")
        assertFalse(config.leap.onlyClass)

        assertTrue(config.autofill.rules.isEmpty(), "there are no default auto-fill rules")
        assertEquals(MatchMode.EXACT, config.autofill.matchMode)
        assertEquals(100, config.autofill.commandDelayMs)

        assertEquals("key.keyboard.right.shift", config.ui.openKey)
    }

    @Test
    fun `the api key is masked to its first five characters in every display`() {
        val config = DsdConfig(api = ApiConfig(key = fakeKey))

        val masked = Mask.apiKey(config.api.key)

        assertEquals("TEST-" + "*".repeat(8), masked)
        assertEquals(fakeKey.length, masked.length)
        assertFalse(masked.contains("KEY-0000"), "the tail of the key must never be displayed")
    }

    @Test
    fun `documented json round trips without losing a field`() {
        val original = DsdConfig(
            api = ApiConfig(key = fakeKey, cacheTtlSeconds = 300),
            stats = StatsConfig(
                onPartyFinderJoin = false,
                showArmorHover = false,
                showFloorHover = false,
                showOwnedHover = false,
            ),
            block = BlockConfig(
                entries = mutableListOf(
                    BlockEntry(
                        uuid = "3f2a1c0b9d8e4f7a6b5c4d3e2f1a0b9c",
                        name = "paritytester",
                        reason = "cheating",
                        addedAt = "2026-11-25T10:32:09Z",
                    ),
                ),
                kickMode = BlockKickMode.AUTO,
                sendKickLine = false,
                informReason = false,
            ),
            leap = LeapConfig(
                template = "Jumped to {name}",
                channel = LeapChannel.CHAT,
                sendOnClick = false,
                sorting = LeapSorting.CUSTOM,
                customOrder = mutableListOf("paritytester", "notkeke"),
                keybindMode = LeapKeybindMode.CLASS,
                scale = 1.25f,
                cardBackground = LeapCardBackground.CLASS_COLOR,
                previewBackdrop = LeapPreviewBackdrop.DIM,
                onlyClass = true,
            ),
            autofill = AutofillConfig(
                rules = mutableListOf(
                    AutofillRule(itemId = "ENDER_PEARL", targetCount = 16, trigger = "Starting in 3 seconds.", enabled = true),
                    AutofillRule(itemId = "SUPERBOOM_TNT", targetCount = 64, trigger = "Starting in 10 seconds.", enabled = false),
                ),
                matchMode = MatchMode.CONTAINS,
                commandDelayMs = 250,
            ),
            ui = UiConfig(openKey = "key.keyboard.g"),
        )

        val decoded = ConfigCodec.decode(ConfigCodec.encode(original))

        assertEquals(original, decoded)
    }

    @Test
    fun `the on disk schema uses the documented field names`() {
        val json = ConfigCodec.encode(DsdConfig())

        // Documented paths (docs/spec/data-types.md); a rename would silently break every user's file.
        assertTrue(json.contains("\"schemaVersion\""))
        assertTrue(json.contains("\"cacheTtlSeconds\": 180"))
        assertTrue(json.contains("\"onPartyFinderJoin\": true"))
        assertTrue(json.contains("\"template\": \"Leaped to {name}\""))
        assertTrue(json.contains("\"matchMode\": \"EXACT\""))
        assertTrue(json.contains("\"previewBackdrop\": \"CLEAN\""))
        assertTrue(json.contains("\"kickMode\": \"OFF\""))
        assertTrue(json.contains("\"commandDelayMs\": 100"))
        assertTrue(json.contains("\"openKey\": \"key.keyboard.right.shift\""))
    }

    @Test
    fun `a hand written documented document decodes to the expected config`() {
        val json = """
            {
              "schemaVersion": 5,
              "api": { "key": "$fakeKey", "cacheTtlSeconds": 300 },
              "stats": { "onPartyFinderJoin": false, "showArmorHover": false,
                         "showFloorHover": false, "showOwnedHover": false },
              "block": {
                "entries": [ { "uuid": "3f2a1c0b9d8e4f7a6b5c4d3e2f1a0b9c", "name": "paritytester",
                               "reason": "cheating", "addedAt": "2026-11-25T10:32:09Z" } ],
                "kickMode": "MANUAL", "sendKickLine": false, "informReason": false
              },
              "leap": {
                "template": "Jumped to {name}", "channel": "CHAT", "sendOnClick": false,
                "sorting": "NAME", "customOrder": [ "paritytester" ], "keybindMode": "CLASS",
                "scale": 1.5, "cardBackground": "CLASS_COLOR", "onlyClass": true
              },
              "autofill": {
                "rules": [ { "itemId": "ENDER_PEARL", "targetCount": 16,
                             "trigger": "Starting in 3 seconds.", "enabled": true } ],
                "matchMode": "CONTAINS", "commandDelayMs": 250
              },
              "ui": { "openKey": "key.keyboard.g" }
            }
        """.trimIndent()

        val config = ConfigCodec.decode(json)

        assertEquals(fakeKey, config.api.key)
        assertEquals(300, config.api.cacheTtlSeconds)
        assertFalse(config.stats.onPartyFinderJoin)
        assertEquals(1, config.block.entries.size)
        assertEquals("paritytester", config.block.entries.single().name)
        assertEquals(BlockKickMode.MANUAL, config.block.kickMode)
        assertEquals("Jumped to {name}", config.leap.template)
        assertEquals(LeapChannel.CHAT, config.leap.channel)
        assertEquals(LeapSorting.NAME, config.leap.sorting)
        assertEquals(listOf("paritytester"), config.leap.customOrder)
        assertEquals(1.5f, config.leap.scale)
        assertEquals(
            AutofillRule(itemId = "ENDER_PEARL", targetCount = 16, trigger = "Starting in 3 seconds.", enabled = true),
            config.autofill.rules.single(),
        )
        assertEquals(MatchMode.CONTAINS, config.autofill.matchMode)
        assertEquals("key.keyboard.g", config.ui.openKey)
    }

    @Test
    fun `an empty document decodes to the documented defaults`() {
        assertEquals(DsdConfig(), ConfigCodec.decode("{}"))
        assertEquals(DsdConfig(), ConfigCodec.decode(""))
        assertEquals(DsdConfig(), ConfigCodec.decode("not json at all"))
    }
}
