package com.notkeke.dsd.ui

import com.notkeke.dsd.core.config.BlockKickMode
import com.notkeke.dsd.core.config.DsdConfig
import com.notkeke.dsd.core.config.LeapCardBackground
import com.notkeke.dsd.core.config.LeapChannel
import com.notkeke.dsd.core.config.LeapKeybindMode
import com.notkeke.dsd.core.config.LeapSorting
import com.notkeke.dsd.core.config.MatchMode
import com.notkeke.dsd.core.util.Mask
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The pure settings description. The screen is only a mapping layer, so the layout contract and every
 * validation rule are pinned here without Minecraft or YACL on the classpath.
 */
class SettingsModelTest {

    private val config = DsdConfig()

    private fun options(): List<OptionSpec> =
        SettingsModel.categories(config).flatMap { category ->
            category.options + category.groups.flatMap { it.options }
        }

    private fun option(id: String): OptionSpec = options().single { it.id == id }

    private inline fun <reified T : OptionSpec> typed(id: String): T = option(id) as T

    @Test
    fun `the seven categories are declared in tab order`() {
        val categories = SettingsModel.categories(config)
        assertEquals(
            listOf("general", "api", "stats", "block", "leap", "autofill", "qol"),
            categories.map { it.id },
        )
        assertEquals(
            listOf(
                "dsd.category.general",
                "dsd.category.api",
                "dsd.category.stats",
                "dsd.category.block",
                "dsd.category.leap",
                "dsd.category.autofill",
                "dsd.category.qol",
            ),
            categories.map { it.titleKey },
        )
        assertTrue(categories.all { it.options.isNotEmpty() || it.groups.any { group -> group.options.isNotEmpty() } })
    }

    @Test
    fun `every user-editable config field appears exactly once`() {
        val expected = setOf(
            "ui.openKey",
            "api.key",
            "api.cacheTtlSeconds",
            "stats.onPartyFinderJoin",
            "stats.showArmorHover",
            "stats.showFloorHover",
            "stats.showOwnedHover",
            "block.entries",
            "block.kickMode",
            "block.sendKickLine",
            "block.informReason",
            "leap.enabled",
            "leap.template",
            "leap.channel",
            "leap.sendOnClick",
            "leap.sorting",
            "leap.customOrder",
            "leap.keybindMode",
            "leap.scale",
            "leap.cardBackground",
            "leap.previewBackdrop",
            "leap.onlyClass",
            "autofill.rules",
            "autofill.matchMode",
            "autofill.commandDelayMs",
            "qol.lagDetector.enabled",
            "qol.lagDetector.thresholdTps",
            "qol.lagDetector.durationSeconds",
            "qol.lagDetector.resendSeconds",
        )

        val fieldIds = options().map { it.id }.filterNot { it.startsWith(ACTION_PREFIX) }
        assertEquals(expected.size, fieldIds.size, "field option count")
        assertEquals(expected, fieldIds.toSet())
        assertEquals(expected.size, fieldIds.toSet().size, "duplicate field bindings")
        fieldIds.forEach { id -> assertEquals(1, fieldIds.count { it == id }, "field $id") }
    }

    @Test
    fun `every category exposes the exact kinds the screen maps`() {
        assertEquals(OptionKind.TEXT, option("api.key").kind)
        assertEquals(OptionKind.SLIDER, option("api.cacheTtlSeconds").kind)
        assertEquals(OptionKind.BOOLEAN, option("stats.onPartyFinderJoin").kind)
        assertEquals(OptionKind.ACTION, option("block.entries").kind)
        assertEquals(OptionKind.CHOICE, option("leap.channel").kind)
        assertEquals(OptionKind.SLIDER, option("leap.scale").kind)
        assertEquals(OptionKind.ACTION, option("autofill.rules").kind)
        assertEquals(OptionKind.CHOICE, option("autofill.matchMode").kind)
    }

    @Test
    fun `enum settings open a choice page, never a dropdown`() {
        // YACL's dropdown popup renders broken on 26.2, so every enum must be a CHOICE option.
        val enums = options().filterIsInstance<EnumOptionSpec>()
        assertEquals(
            listOf(
                "block.kickMode",
                "leap.channel",
                "leap.sorting",
                "leap.keybindMode",
                "leap.cardBackground",
                "leap.previewBackdrop",
                "autofill.matchMode",
            ),
            enums.map { it.id },
        )
        assertTrue(enums.all { it.kind == OptionKind.CHOICE }, "an ENUM/dropdown kind would rebuild the broken popup")
        assertTrue(enums.all { it.values.isNotEmpty() }, "a choice page needs at least one value")
    }

    @Test
    fun `a choice pick writes the value it was asked for`() {
        val spec = typed<EnumOptionSpec>("leap.cardBackground")

        assertTrue(SettingsModel.applyEnumChoice(spec, LeapCardBackground.DARK))
        assertEquals(LeapCardBackground.DARK, config.leap.cardBackground)

        assertTrue(SettingsModel.applyEnumChoice(spec, LeapCardBackground.CLASS_COLOR))
        assertEquals(LeapCardBackground.CLASS_COLOR, config.leap.cardBackground)
    }

    @Test
    fun `a pick from another option never reaches the config`() {
        val spec = typed<EnumOptionSpec>("leap.cardBackground")
        config.leap.cardBackground = LeapCardBackground.DARK

        assertFalse(SettingsModel.applyEnumChoice(spec, LeapSorting.CUSTOM), "foreign enum must be rejected")
        assertFalse(SettingsModel.applyEnumChoice(spec, LeapChannel.CHAT), "same-package foreign enum rejected")
        assertEquals(LeapCardBackground.DARK, config.leap.cardBackground)
    }

    @Test
    fun `enum labels come from one namespaced helper`() {
        assertEquals("dsd.enum.class_color", SettingsModel.enumLabelKey(LeapCardBackground.CLASS_COLOR))
        assertEquals("dsd.enum.odin", SettingsModel.enumLabelKey(LeapSorting.ODIN))
        assertEquals("dsd.enum.corners", SettingsModel.enumLabelKey(LeapKeybindMode.CORNERS))
        assertEquals("dsd.enum.contains", SettingsModel.enumLabelKey(MatchMode.CONTAINS))
        assertEquals("dsd.enum.party", SettingsModel.enumLabelKey(LeapChannel.PARTY))
    }

    @Test
    fun `the api key option shows only the masked key`() {
        config.api.key = "01234567-89ab-cdef-0123-456789abcdef"
        val spec = typed<TextOptionSpec>("api.key")

        assertTrue(spec.masked)
        assertEquals(Mask.apiKey(config.api.key), spec.getter())
        assertEquals("01234" + "*".repeat(31), spec.getter())
        assertFalse(spec.getter().contains("abcdef"))
    }

    @Test
    fun `the api key setter trims but never stores blank input`() {
        val spec = typed<TextOptionSpec>("api.key")
        spec.setter("   ")
        assertEquals("", config.api.key)

        spec.setter("  TEST-KEY-0000  ")
        assertEquals("TEST-KEY-0000", config.api.key)
    }

    @Test
    fun `boolean options write through to the config`() {
        val spec = typed<BooleanOptionSpec>("stats.showArmorHover")
        assertTrue(spec.getter())
        spec.setter(false)
        assertFalse(config.stats.showArmorHover)

        typed<BooleanOptionSpec>("leap.onlyClass").setter(true)
        assertTrue(config.leap.onlyClass)
    }

    @Test
    fun `integer sliders clamp to their documented range`() {
        val ttl = typed<IntSliderOptionSpec>("api.cacheTtlSeconds")
        assertEquals(30, ttl.min)
        assertEquals(600, ttl.max)
        assertEquals(30, ttl.step)
        ttl.setter(0)
        assertEquals(30, config.api.cacheTtlSeconds)
        ttl.setter(10_000)
        assertEquals(600, config.api.cacheTtlSeconds)
        ttl.setter(240)
        assertEquals(240, config.api.cacheTtlSeconds)

        val delay = typed<IntSliderOptionSpec>("autofill.commandDelayMs")
        assertEquals(0, delay.min)
        assertEquals(1000, delay.max)
        assertEquals(50, delay.step)
        delay.setter(-5)
        assertEquals(0, config.autofill.commandDelayMs)
        delay.setter(2_000)
        assertEquals(1000, config.autofill.commandDelayMs)
    }

    @Test
    fun `the leap scale slider clamps between half and double size`() {
        val scale = typed<FloatSliderOptionSpec>("leap.scale")
        assertEquals(0.5f, scale.min)
        assertEquals(2.0f, scale.max)
        scale.setter(0.1f)
        assertEquals(0.5f, config.leap.scale)
        scale.setter(5.0f)
        assertEquals(2.0f, config.leap.scale)
        scale.setter(1.5f)
        assertEquals(1.5f, config.leap.scale)
    }

    @Test
    fun `enum options expose all values and write through`() {
        val channel = typed<EnumOptionSpec>("leap.channel")
        assertEquals(LeapChannel.entries.toList(), channel.values)
        channel.setter(LeapChannel.CHAT)
        assertEquals(LeapChannel.CHAT, config.leap.channel)

        typed<EnumOptionSpec>("leap.sorting").setter(LeapSorting.CUSTOM)
        assertEquals(LeapSorting.CUSTOM, config.leap.sorting)

        typed<EnumOptionSpec>("leap.keybindMode").setter(LeapKeybindMode.CLASS)
        assertEquals(LeapKeybindMode.CLASS, config.leap.keybindMode)

        typed<EnumOptionSpec>("autofill.matchMode").setter(MatchMode.CONTAINS)
        assertEquals(MatchMode.CONTAINS, config.autofill.matchMode)

        val kickMode = typed<EnumOptionSpec>("block.kickMode")
        assertEquals(BlockKickMode.entries.toList(), kickMode.values)
        kickMode.setter(BlockKickMode.MANUAL)
        assertEquals(BlockKickMode.MANUAL, config.block.kickMode)
        kickMode.setter(BlockKickMode.AUTO)
        assertEquals(BlockKickMode.AUTO, config.block.kickMode)
        kickMode.setter(BlockKickMode.OFF)
        assertEquals(BlockKickMode.OFF, config.block.kickMode)
    }

    @Test
    fun `the custom order text field parses a comma separated name list`() {
        val spec = typed<TextOptionSpec>("leap.customOrder")
        spec.setter(" Steve , Alex ,,  Notch ")
        assertEquals(listOf("Steve", "Alex", "Notch"), config.leap.customOrder)
        spec.setter("   ")
        assertTrue(config.leap.customOrder.isEmpty())
    }

    @Test
    fun `the custom order text field also accepts one name per line`() {
        val spec = typed<TextOptionSpec>("leap.customOrder")
        spec.setter("Steve\nAlex\r\nNotch, Philza")
        assertEquals(listOf("Steve", "Alex", "Notch", "Philza"), config.leap.customOrder)
    }

    @Test
    fun `custom order is only enabled while custom sorting is selected`() {
        val spec = typed<TextOptionSpec>("leap.customOrder")
        for (mode in LeapSorting.entries.filterNot { it == LeapSorting.CUSTOM }) {
            config.leap.sorting = mode
            assertFalse(spec.available(), "custom order must be disabled for $mode")
        }

        config.leap.sorting = LeapSorting.CUSTOM
        assertTrue(spec.available())
    }

    @Test
    fun `every multi-value option explains each of its choices`() {
        val enumIds = listOf(
            "block.kickMode",
            "leap.channel",
            "leap.sorting",
            "leap.keybindMode",
            "leap.cardBackground",
            "leap.previewBackdrop",
            "autofill.matchMode",
        )
        enumIds.forEach { id ->
            assertNotNull(option(id).descriptionKey, "missing description for $id")
        }

        listOf("leap.customOrder", "leap.onlyClass").forEach { id ->
            assertNotNull(option(id).descriptionKey, "missing description for $id")
        }
    }

    @Test
    fun `the card background option is a three-way enum bound to the config`() {
        val spec = typed<EnumOptionSpec>("leap.cardBackground")
        assertEquals(LeapCardBackground.entries.toList(), spec.values)
        assertEquals(LeapCardBackground.NONE, spec.getter())

        spec.setter(LeapCardBackground.DARK)
        assertEquals(LeapCardBackground.DARK, config.leap.cardBackground)
        spec.setter(LeapCardBackground.CLASS_COLOR)
        assertEquals(LeapCardBackground.CLASS_COLOR, config.leap.cardBackground)
        spec.setter(LeapCardBackground.NONE)
        assertEquals(LeapCardBackground.NONE, config.leap.cardBackground)
    }

    @Test
    fun `the custom order text field renders the stored list`() {
        config.leap.customOrder = mutableListOf("Steve", "Alex")
        assertEquals("Steve, Alex", typed<TextOptionSpec>("leap.customOrder").getter())
    }

    @Test
    fun `an invalid leap template never reaches the config`() {
        val spec = typed<TextOptionSpec>("leap.template")
        spec.setter("Leaped to")
        assertEquals("Leaped to {name}", config.leap.template)

        spec.setter("Hello {name}!")
        assertEquals("Hello {name}!", config.leap.template)
    }

    @Test
    fun `the open keybind is a click-to-bind action, not a text field`() {
        assertEquals(OptionKind.ACTION, option("ui.openKey").kind)
        assertEquals("dsd.option.ui.open_key", option("ui.openKey").labelKey)
    }

    @Test
    fun `key input validation trims and never echoes the key`() {
        assertInstanceOf(KeyInputResult.Blank::class.java, SettingsModel.validateKeyInput(""))
        assertInstanceOf(KeyInputResult.Blank::class.java, SettingsModel.validateKeyInput("   \n"))

        val valid = SettingsModel.validateKeyInput("  TEST-KEY-0000  ")
        assertInstanceOf(KeyInputResult.Valid::class.java, valid)
        assertEquals("TEST-KEY-0000", (valid as KeyInputResult.Valid).key)
        assertFalse(valid.toString().contains("TEST-KEY-0000"))
    }

    @Test
    fun `template validation requires the literal name placeholder`() {
        assertTrue(SettingsModel.validateTemplate("Leaped to {name}").valid)
        assertTrue(SettingsModel.validateTemplate("{name}").valid)
        assertTrue(SettingsModel.validateTemplate("  hi {name}  ").valid)

        val missing = SettingsModel.validateTemplate("Leaped to you")
        assertFalse(missing.valid)
        assertEquals(TemplateValidation.ERROR_MISSING_PLACEHOLDER, missing.errorKey)

        assertFalse(SettingsModel.validateTemplate("   ").valid)
        assertFalse(SettingsModel.validateTemplate("{} {name").valid)
    }

    @Test
    fun `search requests are validated with the player name rules`() {
        val valid = SettingsModel.searchRequest("  NotKeKe  ")
        assertInstanceOf(SearchRequest.Valid::class.java, valid)
        assertEquals("NotKeKe", (valid as SearchRequest.Valid).name)

        val tooShort = SettingsModel.searchRequest("ab")
        assertInstanceOf(SearchRequest.Invalid::class.java, tooShort)
        assertEquals(SearchRequest.ERROR_INVALID_NAME, (tooShort as SearchRequest.Invalid).errorKey)

        assertEquals(
            SearchRequest.ERROR_INVALID_NAME,
            (SettingsModel.searchRequest("bad name") as SearchRequest.Invalid).errorKey,
        )
    }

    @Test
    fun `the leap category starts with the master switch`() {
        // The kill switch comes first so turning the whole menu off needs no scrolling.
        val leap = SettingsModel.categories(config).single { it.id == "leap" }
        assertEquals("leap.enabled", leap.options.first().id)

        val spec = typed<BooleanOptionSpec>("leap.enabled")
        assertEquals(OptionKind.BOOLEAN, spec.kind)
        assertTrue(spec.getter())

        spec.setter(false)
        assertFalse(config.leap.enabled)
        assertFalse(spec.getter())

        spec.setter(true)
        assertTrue(config.leap.enabled)
    }

    @Test
    fun `the leap category offers a card preview action`() {
        // The preview is the only way to check the card styling without a Spirit Leap menu.
        val spec = option("action.leap.preview")

        assertEquals(OptionKind.ACTION, spec.kind)
        assertEquals("dsd.option.leap.preview", spec.labelKey)
        assertNotNull(spec.descriptionKey)
        assertTrue(
            SettingsModel.categories(config).single { it.id == "leap" }.options.contains(spec),
            "the preview belongs to the Leap category",
        )
    }

    @Test
    fun `action options are namespaced and labelled`() {
        val actions = options().filterIsInstance<ActionOptionSpec>()
        assertTrue(actions.isNotEmpty())
        assertTrue(actions.any { it.id == "block.entries" })
        assertTrue(actions.any { it.id == "autofill.rules" })
        assertTrue(actions.all { it.labelKey.startsWith("dsd.") })
        assertTrue(options().filter { it.id.startsWith(ACTION_PREFIX) }.all { it.kind == OptionKind.ACTION })
    }

    @Test
    fun `the sample stats button lives on the stats page, not general`() {
        // It belongs next to the rest of the stats display settings, not on General.
        val categories = SettingsModel.categories(config)
        val statsPage = categories.single { it.id == "stats" }
        val button = statsPage.options.filterIsInstance<ActionOptionSpec>()
            .single { it.id == "${ACTION_PREFIX}stats.sampleStats" }

        assertEquals(OptionKind.ACTION, button.kind)
        assertEquals("dsd.option.ui.debug_sample_stats", button.labelKey)

        val carriers = categories
            .filter { category -> category.options.any { "sampleStats" in it.id } }
            .map { it.id }
        assertEquals(listOf("stats"), carriers, "only the Stats Display page may host the sample stats action")
    }

    private companion object {
        const val ACTION_PREFIX = "action."
    }
}
