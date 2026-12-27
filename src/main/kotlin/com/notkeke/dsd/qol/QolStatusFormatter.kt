package com.notkeke.dsd.qol

/**
 * Bodies of the manual QOL status lines (the caller adds the standard aqua `DSD> ` prefix through
 * [com.notkeke.dsd.core.text.DsdLine]):
 *
 * ```
 * DSD> Ping: 123ms
 * DSD> TPS: 12.6
 * ```
 *
 * Missing/invalid measurements print `?` in the value position.
 */
object QolStatusFormatter {

    fun pingBody(pingMs: Int?): String {
        val value = pingMs?.takeIf { it >= 0 }?.let { "${it}ms" } ?: "?"
        return "Ping: $value"
    }

    fun tpsBody(tps: Double?): String {
        val value = tps?.takeIf { it.isFinite() }?.let(LagAlertFormatter::formatTps) ?: "?"
        return "TPS: $value"
    }
}
