package com.notkeke.dsd.qol

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Pure play-state ping sampling: request IDs are timestamps echoed by the server's pong, and only
 * responses matching a live request update the ping shown in lag alerts.
 */
class PingTrackerTest {

    private val tracker = PingTracker(intervalMs = 1_000L, timeoutMs = 5_000L, maxRttMs = 2_000)

    @Test
    fun `requests follow the sampling interval and carry a unique timestamp id`() {
        assertEquals(1_000L, tracker.nextRequest(1_000L))
        assertNull(tracker.nextRequest(1_500L))
        assertNull(tracker.nextRequest(1_999L))
        assertEquals(2_000L, tracker.nextRequest(2_000L))
    }

    @Test
    fun `only a pong for one of our live requests updates ping`() {
        assertEquals(1_000L, tracker.nextRequest(1_000L))
        assertNull(tracker.currentPingMs)

        assertFalse(tracker.onPong(999L, 1_025L), "foreign pong id must be ignored")
        assertNull(tracker.currentPingMs)

        assertTrue(tracker.onPong(1_000L, 1_042L))
        assertEquals(42, tracker.currentPingMs)

        assertFalse(tracker.onPong(1_000L, 1_050L), "a request is answered once")
        assertEquals(42, tracker.currentPingMs)
    }

    @Test
    fun `negative and absurdly slow pongs are rejected`() {
        tracker.nextRequest(1_000L)
        assertFalse(tracker.onPong(1_000L, 999L))
        assertNull(tracker.currentPingMs)

        tracker.nextRequest(2_000L)
        assertFalse(tracker.onPong(2_000L, 4_001L), "2001 ms exceeds the 2000 ms cap")
        assertNull(tracker.currentPingMs)

        tracker.nextRequest(3_000L)
        assertTrue(tracker.onPong(3_000L, 3_999L))
        assertEquals(999, tracker.currentPingMs)
    }

    @Test
    fun `timed out requests no longer accept a late pong`() {
        assertEquals(0L, tracker.nextRequest(0L))
        assertEquals(1_000L, tracker.nextRequest(1_000L))
        assertEquals(5_001L, tracker.nextRequest(5_001L), "prunes the first request")

        assertFalse(tracker.onPong(0L, 4_500L))
        assertNull(tracker.currentPingMs)
    }

    @Test
    fun `the latest pong replaces the previous ping`() {
        tracker.nextRequest(0L)
        assertTrue(tracker.onPong(0L, 50L))
        assertEquals(50, tracker.currentPingMs)

        tracker.nextRequest(1_000L)
        assertTrue(tracker.onPong(1_000L, 1_180L))
        assertEquals(180, tracker.currentPingMs)
    }

    @Test
    fun `reset clears pending requests and the last ping`() {
        tracker.nextRequest(0L)
        tracker.onPong(0L, 25L)
        assertEquals(25, tracker.currentPingMs)

        tracker.reset()
        assertNull(tracker.currentPingMs)
        assertFalse(tracker.onPong(0L, 30L))
        assertEquals(100L, tracker.nextRequest(100L))
    }

    @Test
    fun `moving the clock backwards starts a fresh baseline`() {
        assertEquals(1_000L, tracker.nextRequest(1_000L))
        assertEquals(200L, tracker.nextRequest(200L))
        assertTrue(tracker.onPong(200L, 240L))
        assertEquals(40, tracker.currentPingMs)
    }
}
