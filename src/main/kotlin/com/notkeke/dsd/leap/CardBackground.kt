package com.notkeke.dsd.leap

import com.notkeke.dsd.core.config.LeapCardBackground
import com.notkeke.dsd.core.config.LeapConfig

/**
 * Card painting rules, kept out of the Minecraft layer so they are testable.
 *
 * `docs/spec/leap.md` §3: the panel and the title colour are two independent facts. `NONE` drops the
 * panel but keeps the class-coloured title; only a class-coloured panel forces a white title.
 */

/** The translucent grey used by [LeapCardBackground.DARK] (real alpha is applied by the renderer). */
const val DARK_PANEL_RGB: Int = 0x383838

/** Odin's 75% sheet alpha, used by [LeapCardBackground.DARK]. */
const val DARK_PANEL_ALPHA: Int = 0xBF

/** `true` when the title has to be white to stay readable on top of the class-coloured panel. */
val LeapConfig.cardTitleIsWhite: Boolean
    get() = cardBackground == LeapCardBackground.CLASS_COLOR

/** RGB of a class colour, matching Minecraft's legacy colour codes. */
fun classRgb(clazz: DungeonClass): Int = when (clazz) {
    DungeonClass.ARCHER -> 0xFFAA00
    DungeonClass.BERSERK -> 0xAA0000
    DungeonClass.HEALER -> 0xFF55FF
    DungeonClass.MAGE -> 0x55FFFF
    DungeonClass.TANK -> 0x00AA00
    DungeonClass.EMPTY -> 0xFFFFFF
}

/**
 * Fill colour of the card panel, or `null` when nothing is drawn behind the card.
 *
 * The Minecraft layer only converts this value into a draw call, so the three-way decision (and the
 * reported bug — turning the panel off must not turn the class colour off) is covered by unit tests.
 */
fun panelRgb(background: LeapCardBackground, clazz: DungeonClass): Int? = when (background) {
    LeapCardBackground.NONE -> null
    LeapCardBackground.DARK -> DARK_PANEL_RGB
    LeapCardBackground.CLASS_COLOR -> classRgb(clazz)
}

/**
 * Alpha of the card panel, decided by the background mode alone (never by the class).
 *
 * Odin parity: the class-coloured panel is fully opaque (`0xFF`); deriving it from the dark panel's
 * 75% alpha ([DARK_PANEL_ALPHA], `0xBF`) was a bug that washed the class colours out. `NONE` draws
 * no panel at all, so its alpha is `0`.
 */
fun panelAlpha(background: LeapCardBackground): Int = when (background) {
    LeapCardBackground.NONE -> 0
    LeapCardBackground.DARK -> DARK_PANEL_ALPHA
    LeapCardBackground.CLASS_COLOR -> 0xFF
}
