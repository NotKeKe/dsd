package com.notkeke.dsd.qol

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The pure TPS lag state machine from `docs/spec/qol.md`:
 * server sync packets arrive every 20 ticks, so TPS = 20_000 / gapMs. TPS below 18 is low;
 * low for strictly more than one second sends an alert, and repeats respect the resend interval.
 */
class TpsLagDetectorTest {

    private val detector = TpsLagDetector()

    @Test
    fun `the first time packet is only a baseline`() {
        assertFalse(detector.onServerTimePacket(1_000))
        assertEquals(null, detector.lastTps)
    }

    @Test
    fun `healthy twenty tps packets never alert`() {
        assertFalse(detector.onServerTimePacket(0))
        for (now in 1_000L..10_000L step 1_000L) {
            assertFalse(detector.onServerTimePacket(now), "healthy packet at $now ms")
        }
        assertEquals(20.0, detector.lastTps!!, 1e-9)
    }

    @Test
    fun `a low sync interval for more than one second alerts`() {
        assertFalse(detector.onServerTimePacket(0))
        // 2500 ms between syncs measures 8 TPS; low time began at 1111.1 ms, so > 1 s by now.
        assertTrue(detector.onServerTimePacket(2_500))
        assertEquals(8.0, detector.lastTps!!, 1e-9)
    }

    @Test
    fun `a 1200 ms interval is below 18 tps but has not been low for a full second yet`() {
        assertFalse(detector.onServerTimePacket(0))
        assertFalse(detector.onServerTimePacket(1_200))
        assertEquals(20_000.0 / 1_200.0, detector.lastTps!!, 1e-9)

        // At 2311 ms the open interval is still >= 18 TPS (gap 1111 ms).
        assertFalse(detector.onTick(2_311))
        // At 2312 ms it has been below 18 TPS since 1111.1 ms, i.e. over one second.
        assertTrue(detector.onTick(2_312))
    }

    @Test
    fun `exactly the threshold counts as healthy`() {
        val twenty = TpsLagDetector(thresholdTps = 20.0)
        assertFalse(twenty.onServerTimePacket(0))
        assertFalse(twenty.onServerTimePacket(1_000))
        assertFalse(twenty.onServerTimePacket(2_000))
        assertFalse(twenty.onServerTimePacket(3_000))
        assertFalse(twenty.onTick(3_999))
        assertEquals(20.0, twenty.lastTps!!, 1e-9)

        // 18 TPS: an 1111 ms gap measures 18.0018 TPS, above 18.
        assertFalse(detector.onServerTimePacket(0))
        assertFalse(detector.onServerTimePacket(1_111))
        assertTrue(detector.lastTps!! >= 18.0)
        assertFalse(detector.onServerTimePacket(2_222))
    }

    @Test
    fun `a frozen server alerts after one second below threshold without any packet`() {
        assertFalse(detector.onServerTimePacket(0))
        assertFalse(detector.onTick(2_111))
        assertTrue(detector.onTick(2_112))

        // Still frozen: no resend before the default five-second cooldown has elapsed.
        assertFalse(detector.onTick(7_111))
        assertTrue(detector.onTick(7_112))
    }

    @Test
    fun `recovery clears the cooldown and rearms the detector`() {
        assertFalse(detector.onServerTimePacket(0))
        assertFalse(detector.onServerTimePacket(1_200))
        assertTrue(detector.onTick(2_312))

        // Two healthy one-second sync intervals recover.
        assertFalse(detector.onServerTimePacket(2_400))
        assertFalse(detector.onServerTimePacket(3_400))
        assertFalse(detector.onServerTimePacket(4_400))

        // A fresh low episode alerts again once it has lasted over one second.
        assertFalse(detector.onServerTimePacket(5_600))
        assertFalse(detector.onTick(6_711))
        assertTrue(detector.onTick(6_712))
    }

    @Test
    fun `reset forgets the baseline and any low history`() {
        assertFalse(detector.onServerTimePacket(0))
        assertTrue(detector.onServerTimePacket(2_500))
        detector.reset()
        assertEquals(null, detector.lastTps)

        assertFalse(detector.onServerTimePacket(10_000))
        assertFalse(detector.onServerTimePacket(10_500))
    }
}
