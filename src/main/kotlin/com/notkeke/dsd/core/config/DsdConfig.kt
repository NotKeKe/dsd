package com.notkeke.dsd.core.config

/** Where the configured leap message is sent. */
enum class LeapChannel { PARTY, CHAT }

/** How the four leap-menu cards are ordered. */
enum class LeapSorting { ODIN, DSD, CLASS, NAME, CUSTOM, NONE }

/** What the 1-5 hotkeys inside the leap menu mean. */
enum class LeapKeybindMode { CORNERS, CLASS }

/** How auto-fill triggers are compared with the chat line. */
enum class MatchMode { EXACT, CONTAINS }

/**
 * What is drawn behind each leap card.
 *
 * A single choice instead of two booleans: `drawBackground` + `colorStyle` could not express "no
 * panel but keep the class-coloured title", which is exactly what turning the panel off should mean.
 */
enum class LeapCardBackground {

    /** No panel at all — head, class-coloured title and text only. */
    NONE,

    /** Translucent dark grey panel behind the card. */
    DARK,

    /** Translucent panel in the player's class colour; the title switches to white to stay readable. */
    CLASS_COLOR,
}

/**
 * What is drawn behind the whole card cluster in the preview screen.
 *
 * Deliberately separate from [LeapCardBackground]: that one styles each card, this one answers the
 * different question of what the surroundings should look like while you judge those cards.
 */
enum class LeapPreviewBackdrop {

    /** The world, untouched — no blur, no tint. */
    CLEAN,

    /** Vanilla menu blur, the same background the settings screens sit on. */
    BLUR,

    /** The blurred world plus a translucent black sheet. */
    DIM,
}

/** What the block list does when a blocked player joins the dungeon group. */
enum class BlockKickMode { OFF, MANUAL, AUTO }

data class ApiConfig(
    var key: String = "",
    var cacheTtlSeconds: Int = 180,
)

data class StatsConfig(
    var onPartyFinderJoin: Boolean = true,
    var showArmorHover: Boolean = true,
    var showFloorHover: Boolean = true,
    var showOwnedHover: Boolean = true,
)

data class BlockEntry(
    var uuid: String = "",
    var name: String = "",
    var reason: String = "",
    var addedAt: String = "",
)

data class BlockConfig(
    var entries: MutableList<BlockEntry> = mutableListOf(),
    var kickMode: BlockKickMode = BlockKickMode.OFF,
    var sendKickLine: Boolean = true,
    var informReason: Boolean = true,
)

data class LeapConfig(
    /**
     * Master switch for DSD's leap menu.
     *
     * `false` leaves the Spirit Leap / Teleport to Player screen to the vanilla game (or another mod
     * such as Odin): DSD never takes the screen over, never consumes its input and never sends leap
     * messages, while every other feature keeps working. Missing in old configs -> `true`.
     */
    var enabled: Boolean = true,
    var template: String = DEFAULT_TEMPLATE,
    var channel: LeapChannel = LeapChannel.PARTY,
    var sendOnClick: Boolean = true,
    var sorting: LeapSorting = LeapSorting.ODIN,
    var customOrder: MutableList<String> = mutableListOf(),
    var keybindMode: LeapKeybindMode = LeapKeybindMode.CORNERS,
    var scale: Float = 1.0f,
    var cardBackground: LeapCardBackground = LeapCardBackground.NONE,
    var previewBackdrop: LeapPreviewBackdrop = LeapPreviewBackdrop.CLEAN,
    var onlyClass: Boolean = false,
) {
    companion object {
        /** DSD's default leap announcement template. */
        const val DEFAULT_TEMPLATE: String = "Leaped to {name}"

        /** The only placeholder the template supports. */
        const val NAME_PLACEHOLDER: String = "{name}"
    }
}

data class AutofillRule(
    var itemId: String = "",
    var targetCount: Int = 1,
    var trigger: String = "",
    var enabled: Boolean = true,
)

data class AutofillConfig(
    var rules: MutableList<AutofillRule> = mutableListOf(),
    var matchMode: MatchMode = MatchMode.EXACT,
    var commandDelayMs: Int = 100,
)

/** QOL's server TPS watchdog (see `docs/spec/qol.md`). */
data class LagDetectorConfig(
    var enabled: Boolean = true,
    var thresholdTps: Float = 18.0f,
    var durationSeconds: Float = 1.0f,
    var resendSeconds: Int = 5,
)

/** Optional quality-of-life features; independent of DSD's core stats/leap/autofill/block tools. */
data class QolConfig(
    var lagDetector: LagDetectorConfig = LagDetectorConfig(),
)

data class UiConfig(
    var openKey: String = "key.keyboard.right.shift",
)

/**
 * Whole persisted configuration, mirroring DSD's settings but in a single JSON document.
 *
 * Fields are `var` so the settings UI can bind getter/setter pairs directly; everything is still a
 * data class so tests can compare whole documents.
 */
data class DsdConfig(
    var schemaVersion: Int = CURRENT_SCHEMA,
    var api: ApiConfig = ApiConfig(),
    var stats: StatsConfig = StatsConfig(),
    var block: BlockConfig = BlockConfig(),
    var leap: LeapConfig = LeapConfig(),
    var autofill: AutofillConfig = AutofillConfig(),
    var qol: QolConfig = QolConfig(),
    var ui: UiConfig = UiConfig(),
) {
    companion object {
        const val CURRENT_SCHEMA: Int = 5
    }
}
