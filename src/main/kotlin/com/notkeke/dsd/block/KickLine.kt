package com.notkeke.dsd.block

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * The party-chat notice sent before a blocked player is kicked, exactly as DSD wrote it:
 * `Kicking <name>, reason: "<reason>" (added at yyyy-MM-dd HH:mm UTC+0000)`.
 *
 * The timestamp is always UTC and comes from the entry's `addedAt`; the default reason is used
 * whenever the user disabled "inform reason" or stored no reason at all.
 */
object KickLine {

    const val DEFAULT_REASON: String = "You are on the block list"

    private val TIMESTAMP: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT).withZone(ZoneOffset.UTC)

    /** The documented UTC timestamp form, e.g. `2026-11-25 10:32 UTC+0000`. */
    fun formatAddedAt(addedAt: Instant): String = "${TIMESTAMP.format(addedAt)} UTC+0000"

    fun text(name: String, reason: String?, informReason: Boolean, addedAt: Instant): String {
        val shownReason = if (informReason && !reason.isNullOrBlank()) reason.trim() else DEFAULT_REASON
        // DSD used strftime("%Y-%m-%d %H:%M %Z%z") on a UTC-aware datetime: "UTC" + "+0000".
        return """Kicking $name, reason: "$shownReason" (added at ${formatAddedAt(addedAt)})"""
    }
}
