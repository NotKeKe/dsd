package com.notkeke.dsd.stats

import com.notkeke.dsd.core.text.RichText
import com.notkeke.dsd.core.text.Span
import com.notkeke.dsd.core.text.TextColor
import com.notkeke.dsd.core.text.TextStyle

/**
 * Chat lines shared by the stats entry points. Every one of them is prefixed with DSD's
 * `DSD (StatsDisplay)> ` (aqua `DSD`, grey ` (StatsDisplay)`, aqua `> `).
 */
internal object StatsMessages {

    /** UI validation wording, kept identical to `dsd.error.search.invalid_name`. */
    const val INVALID_PLAYER_NAME: String = "That is not a valid player name."

    /**
     * DSD printed this before doing any work; the body is exactly `Searching for <name>...`, white
     * in full (the name included). The error lines below stay red, unlike DSD.
     */
    fun searching(name: String): RichText = prefixed("Searching for $name...", TextColor.WHITE)

    fun error(message: String): RichText = prefixed(message, TextColor.RED)

    private fun prefixed(message: String, color: TextColor): RichText = RichText.of(
        Span("DSD", TextStyle(color = TextColor.AQUA)),
        Span(" (StatsDisplay)", TextStyle(color = TextColor.GRAY)),
        Span("> ", TextStyle(color = TextColor.AQUA)),
        Span(message, TextStyle(color = color)),
    )
}
