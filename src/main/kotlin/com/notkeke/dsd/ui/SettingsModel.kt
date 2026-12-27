package com.notkeke.dsd.ui

import com.notkeke.dsd.core.config.BlockKickMode
import com.notkeke.dsd.core.config.DsdConfig
import com.notkeke.dsd.core.config.LeapCardBackground
import com.notkeke.dsd.core.config.LeapChannel
import com.notkeke.dsd.core.config.LeapConfig
import com.notkeke.dsd.core.config.LeapKeybindMode
import com.notkeke.dsd.core.config.LeapPreviewBackdrop
import com.notkeke.dsd.core.config.LeapSorting
import com.notkeke.dsd.core.config.MatchMode
import com.notkeke.dsd.core.util.Mask
import com.notkeke.dsd.core.util.PlayerName

/**
 * The controller families the screen knows how to map to YACL.
 *
 * There is deliberately no `ENUM`/dropdown kind: YACL's dropdown popup renders broken on 26.2
 * (transparent, drawn over other rows), so every enum setting is a [OptionKind.CHOICE] button that
 * opens [com.notkeke.dsd.ui.screens.ChoiceScreen].
 */
enum class OptionKind { BOOLEAN, SLIDER, TEXT, ACTION, CHOICE }

/**
 * One user-visible setting. Getters/setters bind directly to the live [DsdConfig] instance, so the
 * screen never holds a second copy of a value and a rejected value can never be persisted.
 */
sealed interface OptionSpec {
    val id: String
    val labelKey: String
    val descriptionKey: String?
    val kind: OptionKind

    /**
     * Whether the control is enabled. Evaluated when the screen is built (YACL options are recreated
     * every time the screen opens), so a dependency on another setting is a static availability flag.
     */
    val available: () -> Boolean get() = { true }
}

data class BooleanOptionSpec(
    override val id: String,
    override val labelKey: String,
    override val descriptionKey: String? = null,
    val getter: () -> Boolean,
    val setter: (Boolean) -> Unit,
) : OptionSpec {
    override val kind: OptionKind get() = OptionKind.BOOLEAN
}

data class IntSliderOptionSpec(
    override val id: String,
    override val labelKey: String,
    override val descriptionKey: String? = null,
    val min: Int,
    val max: Int,
    val step: Int,
    val getter: () -> Int,
    val setter: (Int) -> Unit,
    override val available: () -> Boolean = { true },
) : OptionSpec {
    override val kind: OptionKind get() = OptionKind.SLIDER
}

data class FloatSliderOptionSpec(
    override val id: String,
    override val labelKey: String,
    override val descriptionKey: String? = null,
    val min: Float,
    val max: Float,
    val step: Float,
    val getter: () -> Float,
    val setter: (Float) -> Unit,
    override val available: () -> Boolean = { true },
) : OptionSpec {
    override val kind: OptionKind get() = OptionKind.SLIDER
}

data class TextOptionSpec(
    override val id: String,
    override val labelKey: String,
    override val descriptionKey: String? = null,
    /** Masked fields are rendered read-only (the API key never appears in an editable field). */
    val masked: Boolean = false,
    val getter: () -> String,
    val setter: (String) -> Unit,
    override val available: () -> Boolean = { true },
) : OptionSpec {
    override val kind: OptionKind get() = OptionKind.TEXT
}

data class EnumOptionSpec(
    override val id: String,
    override val labelKey: String,
    override val descriptionKey: String? = null,
    val values: List<Enum<*>>,
    val getter: () -> Enum<*>,
    val setter: (Enum<*>) -> Unit,
) : OptionSpec {
    /** Rendered as a button showing the current value; the value list lives on `ChoiceScreen`. */
    override val kind: OptionKind get() = OptionKind.CHOICE
}

/** A button. `id` is either a namespaced action (`action.*`) or the config field it manages. */
data class ActionOptionSpec(
    override val id: String,
    override val labelKey: String,
    override val descriptionKey: String? = null,
) : OptionSpec {
    override val kind: OptionKind get() = OptionKind.ACTION
}

/**
 * One collapsible feature section inside a category (YACL `OptionGroup`), used by QOL so future
 * features can be folded into compact headers instead of lengthening the whole category.
 */
data class GroupSpec(
    val id: String,
    val titleKey: String,
    val descriptionKey: String? = null,
    val collapsed: Boolean = false,
    val options: List<OptionSpec>,
)

data class CategorySpec(
    val id: String,
    val titleKey: String,
    val options: List<OptionSpec> = emptyList(),
    val groups: List<GroupSpec> = emptyList(),
)

sealed interface KeyInputResult {
    data class Valid(val key: String) : KeyInputResult {
        /** Keep the secret out of logs/stack traces even if a caller prints the result. */
        override fun toString(): String = "KeyInputResult.Valid(key=***)"
    }

    data object Blank : KeyInputResult
}

data class TemplateValidation(val valid: Boolean, val errorKey: String? = null) {
    companion object {
        const val ERROR_MISSING_PLACEHOLDER: String = "dsd.error.leap.template_placeholder"
    }
}

sealed interface SearchRequest {
    data class Valid(val name: String) : SearchRequest
    data class Invalid(val errorKey: String) : SearchRequest

    companion object {
        const val ERROR_INVALID_NAME: String = "dsd.error.search.invalid_name"
    }
}

/**
 * The pure description of the settings UI.
 *
 * The YACL screen is a thin mapping layer over this: it creates fresh YACL `Option`s from these
 * specs every time the screen opens (a YACL requirement) and writes every change through the
 * getter/setter pairs, which point at the live `ConfigStore.config`.
 */
object SettingsModel {

    private const val ACTION_PREFIX = "action."

    fun categories(config: DsdConfig): List<CategorySpec> = listOf(
        CategorySpec("general", "dsd.category.general", general(config)),
        CategorySpec("api", "dsd.category.api", api(config)),
        CategorySpec("stats", "dsd.category.stats", stats(config)),
        CategorySpec("block", "dsd.category.block", block(config)),
        CategorySpec("leap", "dsd.category.leap", leap(config)),
        CategorySpec("autofill", "dsd.category.autofill", autofill(config)),
        qol(config),
    )

    private fun general(config: DsdConfig): List<OptionSpec> = listOf(
        // Click-to-bind: the screen opens KeybindCaptureScreen, the user presses a key, and the
        // button label always shows the binding currently in effect. The id is the config field it
        // manages, so the "every config field exactly once" test covers it like block.entries.
        ActionOptionSpec("ui.openKey", "dsd.option.ui.open_key"),
    )

    private fun api(config: DsdConfig): List<OptionSpec> = listOf(
        TextOptionSpec(
            id = "api.key",
            labelKey = "dsd.option.api.key",
            descriptionKey = "dsd.option.api.key.tooltip",
            masked = true,
            getter = { Mask.apiKey(config.api.key) },
            setter = { raw ->
                (validateKeyInput(raw) as? KeyInputResult.Valid)?.let { config.api.key = it.key }
            },
        ),
        IntSliderOptionSpec(
            id = "api.cacheTtlSeconds",
            labelKey = "dsd.option.api.cache_ttl",
            descriptionKey = "dsd.option.api.cache_ttl.tooltip",
            min = 30,
            max = 600,
            step = 30,
            getter = { config.api.cacheTtlSeconds },
            setter = { config.api.cacheTtlSeconds = it.coerceIn(30, 600) },
        ),
        ActionOptionSpec("${ACTION_PREFIX}api.changeKey", "dsd.button.change_key"),
        ActionOptionSpec("${ACTION_PREFIX}api.clearKey", "dsd.button.clear_key"),
        ActionOptionSpec("${ACTION_PREFIX}api.testKey", "dsd.button.test_key"),
    )

    private fun stats(config: DsdConfig): List<OptionSpec> = listOf(
        BooleanOptionSpec(
            id = "stats.onPartyFinderJoin",
            labelKey = "dsd.option.stats.party_finder",
            descriptionKey = "dsd.option.stats.party_finder.tooltip",
            getter = { config.stats.onPartyFinderJoin },
            setter = { config.stats.onPartyFinderJoin = it },
        ),
        BooleanOptionSpec(
            id = "stats.showArmorHover",
            labelKey = "dsd.option.stats.armor_hover",
            getter = { config.stats.showArmorHover },
            setter = { config.stats.showArmorHover = it },
        ),
        BooleanOptionSpec(
            id = "stats.showFloorHover",
            labelKey = "dsd.option.stats.floor_hover",
            getter = { config.stats.showFloorHover },
            setter = { config.stats.showFloorHover = it },
        ),
        BooleanOptionSpec(
            id = "stats.showOwnedHover",
            labelKey = "dsd.option.stats.owned_hover",
            getter = { config.stats.showOwnedHover },
            setter = { config.stats.showOwnedHover = it },
        ),
        // Lives next to the rest of the stats display settings, not on General.
        ActionOptionSpec("${ACTION_PREFIX}stats.sampleStats", "dsd.option.ui.debug_sample_stats"),
        ActionOptionSpec("${ACTION_PREFIX}stats.search", "dsd.button.search"),
    )

    private fun block(config: DsdConfig): List<OptionSpec> = listOf(
        EnumOptionSpec(
            id = "block.kickMode",
            labelKey = "dsd.option.block.kick_mode",
            descriptionKey = "dsd.option.block.kick_mode.tooltip",
            values = BlockKickMode.entries,
            getter = { config.block.kickMode },
            setter = { config.block.kickMode = it as BlockKickMode },
        ),
        BooleanOptionSpec(
            id = "block.sendKickLine",
            labelKey = "dsd.option.block.kick_line",
            descriptionKey = "dsd.option.block.kick_line.tooltip",
            getter = { config.block.sendKickLine },
            setter = { config.block.sendKickLine = it },
        ),
        BooleanOptionSpec(
            id = "block.informReason",
            labelKey = "dsd.option.block.inform_reason",
            descriptionKey = "dsd.option.block.inform_reason.tooltip",
            getter = { config.block.informReason },
            setter = { config.block.informReason = it },
        ),
        ActionOptionSpec("block.entries", "dsd.button.manage_list"),
    )

    private fun leap(config: DsdConfig): List<OptionSpec> = listOf(
        // The master switch comes first so turning the whole menu off needs no scrolling.
        BooleanOptionSpec(
            id = "leap.enabled",
            labelKey = "dsd.option.leap.enabled",
            descriptionKey = "dsd.option.leap.enabled.tooltip",
            getter = { config.leap.enabled },
            setter = { config.leap.enabled = it },
        ),
        TextOptionSpec(
            id = "leap.template",
            labelKey = "dsd.option.leap.template",
            descriptionKey = "dsd.option.leap.template.tooltip",
            getter = { config.leap.template },
            setter = { raw ->
                if (validateTemplate(raw).valid) config.leap.template = raw.trim()
            },
        ),
        EnumOptionSpec(
            id = "leap.channel",
            labelKey = "dsd.option.leap.channel",
            descriptionKey = "dsd.option.leap.channel.tooltip",
            values = LeapChannel.entries,
            getter = { config.leap.channel },
            setter = { value -> (value as? LeapChannel)?.let { config.leap.channel = it } },
        ),
        BooleanOptionSpec(
            id = "leap.sendOnClick",
            labelKey = "dsd.option.leap.send_on_click",
            descriptionKey = "dsd.option.leap.send_on_click.tooltip",
            getter = { config.leap.sendOnClick },
            setter = { config.leap.sendOnClick = it },
        ),
        EnumOptionSpec(
            id = "leap.sorting",
            labelKey = "dsd.option.leap.sorting",
            descriptionKey = "dsd.option.leap.sorting.tooltip",
            values = LeapSorting.entries,
            getter = { config.leap.sorting },
            setter = { value -> (value as? LeapSorting)?.let { config.leap.sorting = it } },
        ),
        TextOptionSpec(
            id = "leap.customOrder",
            labelKey = "dsd.option.leap.custom_order",
            descriptionKey = "dsd.option.leap.custom_order.tooltip",
            getter = { config.leap.customOrder.joinToString(", ") },
            setter = { raw ->
                config.leap.customOrder = raw.split(',', '\n', '\r')
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .toMutableList()
            },
            // Custom order only matters for Custom sorting, so grey it out for every other mode.
            available = { config.leap.sorting == LeapSorting.CUSTOM },
        ),
        EnumOptionSpec(
            id = "leap.keybindMode",
            labelKey = "dsd.option.leap.keybind_mode",
            descriptionKey = "dsd.option.leap.keybind_mode.tooltip",
            values = LeapKeybindMode.entries,
            getter = { config.leap.keybindMode },
            setter = { value -> (value as? LeapKeybindMode)?.let { config.leap.keybindMode = it } },
        ),
        FloatSliderOptionSpec(
            id = "leap.scale",
            labelKey = "dsd.option.leap.scale",
            descriptionKey = "dsd.option.leap.scale.tooltip",
            min = 0.5f,
            max = 2.0f,
            step = 0.1f,
            getter = { config.leap.scale },
            setter = { config.leap.scale = it.coerceIn(0.5f, 2.0f) },
        ),
        EnumOptionSpec(
            id = "leap.cardBackground",
            labelKey = "dsd.option.leap.card_background",
            descriptionKey = "dsd.option.leap.card_background.tooltip",
            values = LeapCardBackground.entries,
            getter = { config.leap.cardBackground },
            setter = { value -> (value as? LeapCardBackground)?.let { config.leap.cardBackground = it } },
        ),
        EnumOptionSpec(
            id = "leap.previewBackdrop",
            labelKey = "dsd.option.leap.preview_backdrop",
            descriptionKey = "dsd.option.leap.preview_backdrop.tooltip",
            values = LeapPreviewBackdrop.entries,
            getter = { config.leap.previewBackdrop },
            setter = { value -> (value as? LeapPreviewBackdrop)?.let { config.leap.previewBackdrop = it } },
        ),
        BooleanOptionSpec(
            id = "leap.onlyClass",
            labelKey = "dsd.option.leap.only_class",
            descriptionKey = "dsd.option.leap.only_class.tooltip",
            getter = { config.leap.onlyClass },
            setter = { config.leap.onlyClass = it },
        ),
        ActionOptionSpec(
            id = "action.leap.preview",
            labelKey = "dsd.option.leap.preview",
            descriptionKey = "dsd.option.leap.preview.tooltip",
        ),
    )

    private fun autofill(config: DsdConfig): List<OptionSpec> = listOf(
        EnumOptionSpec(
            id = "autofill.matchMode",
            labelKey = "dsd.option.autofill.match_mode",
            descriptionKey = "dsd.option.autofill.match_mode.tooltip",
            values = MatchMode.entries,
            getter = { config.autofill.matchMode },
            setter = { value -> (value as? MatchMode)?.let { config.autofill.matchMode = it } },
        ),
        IntSliderOptionSpec(
            id = "autofill.commandDelayMs",
            labelKey = "dsd.option.autofill.command_delay",
            descriptionKey = "dsd.option.autofill.command_delay.tooltip",
            min = 0,
            max = 1000,
            step = 50,
            getter = { config.autofill.commandDelayMs },
            setter = { config.autofill.commandDelayMs = it.coerceIn(0, 1000) },
        ),
        ActionOptionSpec("autofill.rules", "dsd.button.manage_rules"),
    )

    private fun qol(config: DsdConfig): CategorySpec = CategorySpec(
        id = "qol",
        titleKey = "dsd.category.qol",
        groups = listOf(
            GroupSpec(
                id = "qol.lagDetector",
                titleKey = "dsd.group.qol.lag_detector",
                descriptionKey = "dsd.group.qol.lag_detector.description",
                collapsed = true,
                options = lagDetectorOptions(config),
            ),
        ),
    )

    private fun lagDetectorOptions(config: DsdConfig): List<OptionSpec> {
        val lag = config.qol.lagDetector
        return listOf(
            BooleanOptionSpec(
                id = "qol.lagDetector.enabled",
                labelKey = "dsd.option.qol.lag_detector.enabled",
                descriptionKey = "dsd.option.qol.lag_detector.enabled.tooltip",
                getter = { lag.enabled },
                setter = { lag.enabled = it },
            ),
            FloatSliderOptionSpec(
                id = "qol.lagDetector.thresholdTps",
                labelKey = "dsd.option.qol.lag_detector.threshold_tps",
                descriptionKey = "dsd.option.qol.lag_detector.threshold_tps.tooltip",
                min = 1.0f,
                max = 20.0f,
                step = 0.5f,
                getter = { lag.thresholdTps },
                setter = { lag.thresholdTps = it.coerceIn(1.0f, 20.0f) },
                available = { lag.enabled },
            ),
            FloatSliderOptionSpec(
                id = "qol.lagDetector.durationSeconds",
                labelKey = "dsd.option.qol.lag_detector.duration_seconds",
                descriptionKey = "dsd.option.qol.lag_detector.duration_seconds.tooltip",
                min = 0.1f,
                max = 10.0f,
                step = 0.1f,
                getter = { lag.durationSeconds },
                setter = { lag.durationSeconds = it.coerceIn(0.1f, 10.0f) },
                available = { lag.enabled },
            ),
            IntSliderOptionSpec(
                id = "qol.lagDetector.resendSeconds",
                labelKey = "dsd.option.qol.lag_detector.resend_seconds",
                descriptionKey = "dsd.option.qol.lag_detector.resend_seconds.tooltip",
                min = 1,
                max = 60,
                step = 1,
                getter = { lag.resendSeconds },
                setter = { lag.resendSeconds = it.coerceIn(1, 60) },
                available = { lag.enabled },
            ),
        )
    }

    /** The single place that turns an enum constant into its language key (`dsd.enum.class_color`). */
    fun enumLabelKey(value: Enum<*>): String = "dsd.enum." + value.name.lowercase()

    /**
     * Applies a pick from `ChoiceScreen`.
     *
     * Returns `true` when the value belonged to [spec] and was written to the live config; `false` for a
     * foreign constant, so a mis-wired picker can never corrupt another setting.
     */
    fun applyEnumChoice(spec: EnumOptionSpec, value: Enum<*>): Boolean {
        val chosen = spec.values.firstOrNull { it == value } ?: return false
        spec.setter(chosen)
        return true
    }

    /** Blank (or whitespace-only) input is never a key; the result never contains an error echo. */
    fun validateKeyInput(raw: String): KeyInputResult {
        val trimmed = raw.trim()
        return if (trimmed.isEmpty()) KeyInputResult.Blank else KeyInputResult.Valid(trimmed)
    }

    /** The leap template must contain the literal `{name}` placeholder. */
    fun validateTemplate(raw: String): TemplateValidation {
        val trimmed = raw.trim()
        return if (trimmed.contains(LeapConfig.NAME_PLACEHOLDER)) {
            TemplateValidation(valid = true)
        } else {
            TemplateValidation(valid = false, errorKey = TemplateValidation.ERROR_MISSING_PLACEHOLDER)
        }
    }

    /** Player-name search input, normalised with the same rules the stats feature uses. */
    fun searchRequest(rawName: String): SearchRequest {
        val normalized = PlayerName.normalize(rawName)
        return if (normalized != null) {
            SearchRequest.Valid(normalized)
        } else {
            SearchRequest.Invalid(SearchRequest.ERROR_INVALID_NAME)
        }
    }
}
