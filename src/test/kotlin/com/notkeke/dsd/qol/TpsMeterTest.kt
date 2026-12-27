package com.notkeke.dsd.qol

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/** Manual `/dsd tps` measurement, independent of the lag detector's alert state. */
class TpsMeterTest {

    private val meter = TpsMeter()

    @Test
    fun `the first time packet is only a baseline`() {
        meter.onServerTimePacket(1_000)
        assertNull(meter.currentTps)
        meter.onTick(1_500)
        assertNull(meter.currentTps, "ticks cannot invent a TPS before one interval completed")
    }

    @Test
    fun `a completed sync interval reports its measured tps`() {
        meter.onServerTimePacket(0)
        meter.onServerTimePacket(1_000)
        assertEquals(20.0, meter.currentTps!!, 1e-9)

        meter.onServerTimePacket(2_587)
        assertEquals(20_000.0 / 1_587.0, meter.currentTps!!, 1e-9)
        assertEquals("12.6", LagAlertFormatter.formatTps(meter.currentTps!!))
    }

    @Test
    fun `ticks lower an overdue estimate but never raise it after a low sample`() {
        meter.onServerTimePacket(0)
        meter.onServerTimePacket(1_333) // 15.0 TPS
        assertEquals(20_000.0 / 1_333.0, meter.currentTps!!, 1e-9)

        // The open interval starts faster than the last completed one; the estimate must not jump up.
        meter.onTick(2_000)
        assertEquals(20_000.0 / 1_333.0, meter.currentTps!!, 1e-9)
        // Once the open interval is longer than the last one, TPS has dropped further.
        meter.onTick(3_000)
        assertEquals(20_000.0 / 1_667.0, meter.currentTps!!, 1e-9)
    }

    @Test
    fun `a healthy completed interval raises tps back to full speed`() {
        meter.onServerTimePacket(0)
        meter.onServerTimePacket(1_400)
        assertEquals(20_000.0 / 1_400.0, meter.currentTps!!, 1e-9)

        meter.onServerTimePacket(2_400) // 1000 ms after the last packet
        assertEquals(20.0, meter.currentTps!!, 1e-9)
    }

    @Test
    fun `sub-second intervals are capped at twenty tps`() {
        meter.onServerTimePacket(0)
        meter.onServerTimePacket(500)
        assertEquals(20.0, meter.currentTps!!, 1e-9)
    }

    @Test
    fun `reset and a backwards clock forget the old world`() {
        meter.onServerTimePacket(0)
        meter.onServerTimePacket(1_500)
        assertEquals(20_000.0 / 1_500.0, meter.currentTps!!, 1e-9)

        meter.reset()
        assertNull(meter.currentTps)
        meter.onServerTimePacket(100)
        assertNull(meter.currentTps)

        meter.onServerTimePacket(200)
        assertEquals(20.0, meter.currentTps!!, 1e-9)
        meter.onServerTimePacket(150) // backwards -> new baseline only
        assertNull(meter.currentTps)
        meter.onServerTimePacket(1_150)
        assertEquals(20.0, meter.currentTps!!, 1e-9)
    }
}
