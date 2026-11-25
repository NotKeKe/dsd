package com.notkeke.dsd.leap

import com.notkeke.dsd.core.text.RichText
import com.notkeke.dsd.core.text.Span
import com.notkeke.dsd.core.text.TextColor
import com.notkeke.dsd.core.text.TextStyle

/**
 * User-facing leap strings (`docs/spec/leap.md` §3).
 *
 * DSD prefixes its own output with `DSD> ` so it cannot be mistaken for a Hypixel message; the exact
 * wording is part of the port specification, so it lives in the pure layer where it can be asserted.
 */
object LeapMessages {

    /** Prefix of every DSD chat line. */
    const val PREFIX: String = "DSD> "

    /** Shown when a dead party member's card is clicked. */
    const val DEAD_PLAYER: String = "This player is dead, can't leap."

    fun deadPlayer(): RichText = RichText.of(
        Span(PREFIX, TextStyle(color = TextColor.GRAY)),
        Span(DEAD_PLAYER, TextStyle(color = TextColor.RED)),
    )
}
