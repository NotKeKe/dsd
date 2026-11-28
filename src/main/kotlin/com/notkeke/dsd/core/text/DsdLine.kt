package com.notkeke.dsd.core.text

/**
 * Every DSD-owned chat line belongs here: the aqua `DSD> ` prefix and the body colour are built in
 * one place, so the mod's output is always recognisable and never mistaken for a Hypixel message.
 */
object DsdLine {

    const val PREFIX: String = "DSD> "

    /**
     * The prefix (aqua) followed by [message] in [color] — green for a valid key, red otherwise.
     *
     * Returns exactly two spans and never attaches a tooltip.
     */
    fun text(message: String, color: TextColor): RichText = RichText(
        listOf(
            Span(PREFIX, TextStyle(color = TextColor.AQUA)),
            Span(message, TextStyle(color = color)),
        ),
    )
}
