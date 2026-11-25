package com.notkeke.dsd.core.net

/**
 * Maps HTTP failures to the exact chat lines DSD printed, so the port stays familiar:
 * `Hypixel API error: <status>` with an optional ` (<cause>)`.
 */
object ApiErrorMapper {

    fun defaultCause(status: Int): String? = when {
        status == 401 || status == 403 -> "Invalid API key"
        status == 429 -> "Rate limit exceeded"
        status in 500..599 -> "Hypixel server error"
        else -> null
    }

    fun errorLine(status: Int, cause: String?): String {
        val effective = cause?.trim()?.takeIf { it.isNotEmpty() } ?: defaultCause(status)
        return if (effective != null) "Hypixel API error: $status ($effective)" else "Hypixel API error: $status"
    }
}
