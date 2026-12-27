package com.notkeke.dsd.qol

import kotlin.math.floor

/**
 * Builds the exact party-chat line for one lag alert:
 *
 *     DSD> Lag detected (TPS: 17.9, Ping: 42)
 *
 * TPS is floored to one decimal place so a value just below the threshold (for example 17.985
 * against 18.0) still displays as low (`17.9`) instead of rounding up to a healthy-looking `18.0`.
 * Ping is the most recent play-state round-trip time in milliseconds measured by [PingTracker];
 * a missing/unavailable value is shown as `?`.
 */
object LagAlertFormatter {

    fun format(tps: Double, pingMs: Int?): String {
        val ping = pingMs?.takeIf { it >= 0 }?.toString() ?: "?"
        return "${QolFeature.LAG_MESSAGE} (TPS: ${formatTps(tps)}, Ping: $ping)"
    }

    /** Floors/clamps a TPS estimate to the one-decimal form shared by alerts and `/dsd tps`. */
    fun formatTps(tps: Double): String {
        val safe = if (tps.isFinite()) tps.coerceIn(0.0, TpsLagDetector.NOMINAL_TPS) else 0.0
        val tenths = floor(safe * 10.0).toLong()
        return "${tenths / 10}.${tenths % 10}"
    }
}
