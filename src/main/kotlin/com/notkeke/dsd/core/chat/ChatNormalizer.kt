package com.notkeke.dsd.core.chat

/**
 * Turns a raw chat line into the plain text every feature reasons about.
 *
 * DSD read `latest.log`, so its triggers were written against the text *after* the `[CHAT]` marker.
 * The marker is still honoured here so saved auto-fill triggers keep matching, but the mod itself
 * receives live chat components and simply passes their text through.
 */
object ChatNormalizer {

    private const val LOG_MARKER = "[CHAT]"

    private val FORMATTING = Regex("\u00a7.")

    fun strip(text: String): String = FORMATTING.replace(text, "")

    fun normalize(text: String): String = strip(text).trim()

    /** Returns the message content with formatting removed, or `null` when there is nothing left. */
    fun chatContent(rawLine: String): String? {
        val markerIndex = rawLine.indexOf(LOG_MARKER)
        val body = if (markerIndex >= 0) rawLine.substring(markerIndex + LOG_MARKER.length) else rawLine
        return strip(body).trim().ifEmpty { null }
    }
}
