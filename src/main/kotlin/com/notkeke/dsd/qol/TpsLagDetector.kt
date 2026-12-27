package com.notkeke.dsd.qol

/**
 * Pure server-TPS watchdog fed by Minecraft time-sync packets and client ticks.
 *
 * The server broadcasts `ClientboundSetTimePacket` every 20 ticks. Measuring the interval between
 * those packets gives an average server TPS (the same formula Odin's `ServerUtils` uses):
 *
 *     tps = 20 ticks * 1000 ms / intervalMs
 *
 * A low interval starts being low when its length exceeds `lowGapMs`. Between packets the open
 * interval also counts as low once the server is overdue past `lowGapMs`, so a completely frozen
 * server still triggers. Only once low time is strictly longer than [sustainedMs] does an
 * observation return `true`; [resendIntervalMs] throttles repeats within the same low episode, and
 * a healthy completed packet interval rearms it.
 *
 * No Minecraft type or global clock is used here; callers pass millisecond timestamps.
 */
class TpsLagDetector(
    thresholdTps: Double = DEFAULT_THRESHOLD_TPS,
    sustainedMs: Long = DEFAULT_SUSTAINED_MS,
    resendIntervalMs: Long = DEFAULT_RESEND_INTERVAL_MS,
) {

    private val thresholdTps: Double = thresholdTps.coerceIn(MIN_THRESHOLD_TPS, MAX_THRESHOLD_TPS)
    private val sustainedMs: Long = sustainedMs.coerceAtLeast(0L)
    private val resendIntervalMs: Long = resendIntervalMs.coerceAtLeast(0L)
    private val lowGapMs: Double = NOMINAL_TPS * 1000.0 / this.thresholdTps

    private var lastSyncMs: Long? = null
    private var lowSinceMs: Double? = null
    private var lastAlertMs: Long? = null

    /** Most recently measured TPS; `null` until a second time packet completes an interval. */
    var lastTps: Double? = null
        private set

    /** Feeds one received server time packet. Returns `true` when a party alert is due now. */
    fun onServerTimePacket(nowMs: Long): Boolean {
        val previous = lastSyncMs
        if (previous == null) {
            lastSyncMs = nowMs
            return false
        }
        if (nowMs <= previous) {
            if (nowMs < previous) {
                reset()
                lastSyncMs = nowMs
            }
            return false
        }

        val gap = nowMs - previous
        val tps = NOMINAL_TPS * 1000.0 / gap.toDouble()
        lastTps = tps
        lastSyncMs = nowMs

        if (tps < thresholdTps) {
            if (lowSinceMs == null) lowSinceMs = previous + lowGapMs
            return alertIfDue(nowMs)
        }

        lowSinceMs = null
        lastAlertMs = null
        return false
    }

    /** Polls the open sync interval so a frozen server is detected without waiting for a packet. */
    fun onTick(nowMs: Long): Boolean {
        val previous = lastSyncMs ?: return false
        if (nowMs <= previous) return false

        val gap = nowMs - previous
        val tps = NOMINAL_TPS * 1000.0 / gap.toDouble()
        if (tps >= thresholdTps) return false

        lastTps = tps
        if (lowSinceMs == null) lowSinceMs = previous + lowGapMs
        return alertIfDue(nowMs)
    }

    /** Forgets the baseline, low timer and cooldown (world/server/party change or feature off). */
    fun reset() {
        lastSyncMs = null
        lowSinceMs = null
        lastAlertMs = null
        lastTps = null
    }

    private fun alertIfDue(nowMs: Long): Boolean {
        val since = lowSinceMs ?: return false
        if (nowMs - since <= sustainedMs.toDouble()) return false

        val lastAlert = lastAlertMs
        if (lastAlert != null && nowMs - lastAlert < resendIntervalMs) return false

        lastAlertMs = nowMs
        return true
    }

    companion object {
        const val NOMINAL_TPS: Double = 20.0
        const val DEFAULT_THRESHOLD_TPS: Double = 18.0
        const val MIN_THRESHOLD_TPS: Double = 1.0
        const val MAX_THRESHOLD_TPS: Double = 20.0
        const val DEFAULT_SUSTAINED_MS: Long = 1_000L
        const val DEFAULT_RESEND_INTERVAL_MS: Long = 5_000L
    }
}
