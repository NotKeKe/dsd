package com.notkeke.dsd.qol

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Exact party-chat wording for a lag alert, including live TPS and ping suffixes. */
class LagAlertFormatterTest {

    @Test
    fun `the alert keeps the dsd prefix and appends tps and ping in parentheses`() {
        assertEquals(
            "DSD> lag detected (TPS: 8.0, Ping: 42)",
            LagAlertFormatter.format(tps = 8.0, pingMs = 42),
        )
    }

    @Test
    fun `tps is floored to one decimal so a low alert never displays the threshold as healthy`() {
        assertEquals(
            "DSD> lag detected (TPS: 17.9, Ping: 42)",
            LagAlertFormatter.format(tps = 17.985, pingMs = 42),
        )
        assertEquals(
            "DSD> lag detected (TPS: 17.9, Ping: 42)",
            LagAlertFormatter.format(tps = 17.9999, pingMs = 42),
        )
    }

    @Test
    fun `tps is kept inside zero to twenty and uses one decimal place`() {
        assertEquals(
            "DSD> lag detected (TPS: 0.0, Ping: 0)",
            LagAlertFormatter.format(tps = -3.0, pingMs = 0),
        )
        assertEquals(
            "DSD> lag detected (TPS: 20.0, Ping: 0)",
            LagAlertFormatter.format(tps = 25.0, pingMs = 0),
        )
        assertEquals(
            "DSD> lag detected (TPS: 0.0, Ping: 1)",
            LagAlertFormatter.format(tps = Double.NaN, pingMs = 1),
        )
        assertEquals(
            "DSD> lag detected (TPS: 12.3, Ping: 1)",
            LagAlertFormatter.format(tps = 12.3456, pingMs = 1),
        )
    }

    @Test
    fun `a missing or negative ping is shown as a question mark`() {
        assertEquals(
            "DSD> lag detected (TPS: 15.0, Ping: ?)",
            LagAlertFormatter.format(tps = 15.0, pingMs = null),
        )
        assertEquals(
            "DSD> lag detected (TPS: 15.0, Ping: ?)",
            LagAlertFormatter.format(tps = 15.0, pingMs = -1),
        )
    }
}
