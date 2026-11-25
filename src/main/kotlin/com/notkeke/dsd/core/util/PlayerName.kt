package com.notkeke.dsd.core.util

/**
 * Validation/normalisation of player names typed into the UI or read from chat.
 *
 * Minecraft names are 3-16 characters from `[A-Za-z0-9_]`.
 */
object PlayerName {

    private val VALID = Regex("^[A-Za-z0-9_]{3,16}$")

    /** Returns the trimmed name when it is a legal Minecraft name, otherwise `null`. */
    fun normalize(raw: String): String? {
        val trimmed = raw.trim()
        return trimmed.takeIf { VALID.matches(it) }
    }
}
