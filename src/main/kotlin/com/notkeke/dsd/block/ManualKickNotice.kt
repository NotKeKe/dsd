package com.notkeke.dsd.block

import com.notkeke.dsd.core.config.BlockEntry
import com.notkeke.dsd.core.text.ClickAction
import com.notkeke.dsd.core.text.RichText
import com.notkeke.dsd.core.text.Span
import com.notkeke.dsd.core.text.TextColor
import com.notkeke.dsd.core.text.TextStyle
import java.time.Instant
import java.util.Locale

/**
 * The chat notice shown in manual-kick mode.
 *
 * `reason` carries the stored reason and the added-at time as a hover tooltip; `HERE` is a
 * client-handled click action (see [clickId]). Nothing is kicked or sent to party chat until the
 * link is clicked.
 */
object ManualKickNotice {

    /** The local click-callback key for this joiner's HERE span. */
    fun clickId(playerName: String): String =
        "block.manual-kick." + playerName.trim().lowercase(Locale.ROOT)

    fun build(playerName: String, entry: BlockEntry, addedAt: Instant): RichText {
        val name = playerName.trim()
        val reason = entry.reason.trim().ifEmpty { KickLine.DEFAULT_REASON }
        val hover = listOf(
            RichText.text("Reason: $reason", TextColor.GRAY),
            RichText.text("Added at ${KickLine.formatAddedAt(addedAt)}", TextColor.GRAY),
        )
        return RichText.of(
            Span("DSD", TextStyle(color = TextColor.AQUA)),
            Span("(Block list)", TextStyle(color = TextColor.GRAY)),
            Span("> ", TextStyle(color = TextColor.AQUA)),
            Span("$name is in your block list. See "),
            Span(
                text = "reason",
                style = TextStyle(color = TextColor.GOLD, underlined = true),
                hover = hover,
            ),
            Span(". Click "),
            Span(
                text = "HERE",
                style = TextStyle(color = TextColor.AQUA, underlined = true, bold = true),
                click = ClickAction.ClientAction(clickId(name)),
            ),
            Span(" to kick user."),
        )
    }
}
