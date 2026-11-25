package com.notkeke.dsd.leap

import com.notkeke.dsd.core.config.LeapConfig

/**
 * The message sent when a leap happens.
 *
 * Ported from Odin's `LeapAnnounce` behaviour (BSD-3-Clause) — see NOTICE — but DSD makes the text
 * user-configurable, so it is a template instead of a fixed string.
 *
 * Only the literal [NAME_PLACEHOLDER] is replaced. `String.format` is deliberately never used: a
 * template such as `Leaped to {name} {0}` must keep `{0}` as text instead of throwing or being
 * substituted.
 */
object LeapTemplate {

    /** The one supported placeholder. */
    const val NAME_PLACEHOLDER: String = LeapConfig.NAME_PLACEHOLDER

    /** `Leaped to {name}` — DSD's default leap announcement. */
    const val DEFAULT: String = LeapConfig.DEFAULT_TEMPLATE

    /** Substitutes the player name; every other `{…}` token is left untouched. */
    fun render(template: String, name: String): String = template.replace(NAME_PLACEHOLDER, name)

    /** `true` when the template contains the placeholder the feature needs. */
    fun validate(template: String): Boolean = template.contains(NAME_PLACEHOLDER)
}
