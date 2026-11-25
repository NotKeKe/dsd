package com.notkeke.dsd.core.util

/**
 * Secret masking for everything the user can see: UI labels, chat output, logs.
 *
 * Rule (owner requirement): after saving, an API key is displayed as its first 5 characters followed
 * by `*` for every hidden character. Keys of 5 characters or fewer are hidden entirely, because
 * showing half of a short secret is still leaking it.
 */
object Mask {

    private const val VISIBLE_PREFIX = 5

    /** Hard cap on the star padding so a corrupted config cannot produce an absurd UI line. */
    private const val MAX_STARS = 40

    private const val NOT_SET = "(not set)"

    fun apiKey(key: String): String {
        val trimmed = key.trim()
        if (trimmed.isEmpty()) return NOT_SET
        if (trimmed.length <= VISIBLE_PREFIX) return "*".repeat(trimmed.length)

        val stars = (trimmed.length - VISIBLE_PREFIX).coerceAtMost(MAX_STARS)
        return trimmed.take(VISIBLE_PREFIX) + "*".repeat(stars)
    }
}
