package com.notkeke.dsd.qol

/**
 * Pure always-on TPS measurement for the manual `/dsd tps` command.
 *
 * The alert path has its own threshold/low-duration state machine; this meter only answers "what
 * was the latest server TPS estimate?" using the same 20-ticks time-sync cadence:
 *
 * * the first packet establishes a baseline and cannot produce a value yet;
 * * each completed interval reports `20_000 / gapMs` clamped to `0.0..20.0`;
 * * client ticks only lower an already measured value when the next sync is overdue, so a frozen
 *   server decays instead of waiting forever, while a fresh packet can raise it back on recovery.
 *
 * [reset] clears the baseline and value on world/server changes.
 */
class TpsMeter {

    var currentTps: Double? = null
        private set

    private var lastSyncMs: Long? = null

    fun onServerTimePacket(nowMs: Long) {
        val previous = lastSyncMs
        if (previous == null || nowMs < previous) {
            reset()
            lastSyncMs = nowMs
            return
        }
        if (nowMs == previous) return

        currentTps = tpsFor(nowMs - previous)
        lastSyncMs = nowMs
    }

    fun onTick(nowMs: Long) {
        val previous = lastSyncMs ?: return
        val latest = currentTps ?: return
        if (nowMs <= previous) return

        val open = tpsFor(nowMs - previous)
        if (open < latest) currentTps = open
    }

    fun reset() {
        lastSyncMs = null
        currentTps = null
    }

    private fun tpsFor(gapMs: Long): Double =
        (TpsLagDetector.NOMINAL_TPS * 1_000.0 / gapMs.toDouble())
            .coerceIn(0.0, TpsLagDetector.NOMINAL_TPS)

}
