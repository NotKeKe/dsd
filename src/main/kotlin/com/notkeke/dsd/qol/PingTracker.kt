package com.notkeke.dsd.qol

/**
 * Pure play-state ping sampling.
 *
 * Every [intervalMs] the Minecraft adapter asks [nextRequest] for a timestamp to send as a
 * `ServerboundPingRequestPacket`; the server echoes it in a `ClientboundPongResponsePacket` and
 * [onPong] records the round-trip time. This measures the real client↔server latency instead of
 * trusting the tab-list latency (Hypixel can report `1` for the local player while the actual
 * connection is much slower).
 *
 * Only pongs matching a live request are accepted; foreign, duplicate, negative and absurdly slow
 * responses are ignored. Requests older than [timeoutMs] are pruned before a new sample is sent, so
 * an old pong cannot revive a stale request. [currentPingMs] keeps the most recent valid RTT and is
 * `null` until one arrives or after [reset].
 */
class PingTracker(
    intervalMs: Long = DEFAULT_INTERVAL_MS,
    timeoutMs: Long = DEFAULT_TIMEOUT_MS,
    maxRttMs: Int = DEFAULT_MAX_RTT_MS,
) {

    private val intervalMs: Long = intervalMs.coerceAtLeast(1L)
    private val timeoutMs: Long = timeoutMs.coerceAtLeast(1L)
    private val maxRttMs: Long = maxRttMs.coerceAtLeast(1).toLong()

    private var lastRequestAt: Long? = null
    private val pending: MutableMap<Long, Long> = HashMap()

    /** Most recent valid round-trip time in milliseconds, or `null` when no pong has arrived. */
    var currentPingMs: Int? = null
        private set

    /**
     * Returns the request id/timestamp to send now, or `null` while the sampling interval has not
     * elapsed. A clock moving backwards starts a fresh baseline.
     */
    fun nextRequest(nowMs: Long): Long? {
        val previous = lastRequestAt
        if (previous != null && nowMs < previous) reset()

        val last = lastRequestAt
        if (last != null && nowMs - last < intervalMs) return null

        pruneExpired(nowMs)
        lastRequestAt = nowMs
        pending[nowMs] = nowMs
        return nowMs
    }

    /**
     * Handles a pong echoing [requestId]. Returns `true` only when it belongs to a pending request
     * and yields a sane round-trip time (`0..maxRttMs`).
     */
    fun onPong(requestId: Long, receivedAtMs: Long): Boolean {
        val sentAt = pending.remove(requestId) ?: return false
        val rtt = receivedAtMs - sentAt
        if (rtt < 0L || rtt > maxRttMs) return false
        currentPingMs = rtt.toInt()
        return true
    }

    /** Forgets pending requests and the last ping (world/server/party change or feature off). */
    fun reset() {
        lastRequestAt = null
        pending.clear()
        currentPingMs = null
    }

    private fun pruneExpired(nowMs: Long) {
        pending.entries.removeAll { (_, sentAt) -> nowMs - sentAt > timeoutMs }
    }

    companion object {
        const val DEFAULT_INTERVAL_MS: Long = 1_000L
        const val DEFAULT_TIMEOUT_MS: Long = 5_000L
        const val DEFAULT_MAX_RTT_MS: Int = 10_000
    }
}
