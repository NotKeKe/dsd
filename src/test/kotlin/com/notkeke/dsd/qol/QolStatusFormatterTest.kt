package com.notkeke.dsd.qol

import com.notkeke.dsd.core.text.DsdLine
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Exact `/dsd ping` and `/dsd tps` chat lines requested by the owner. */
class QolStatusFormatterTest {

    @Test
    fun `ping reports an integer millisecond value`() {
        assertEquals("DSD> Ping: 123ms", DsdLine.PREFIX + QolStatusFormatter.pingBody(123))
        assertEquals("DSD> Ping: 0ms", DsdLine.PREFIX + QolStatusFormatter.pingBody(0))
    }

    @Test
    fun `missing or invalid ping is a question mark`() {
        assertEquals("DSD> Ping: ?", DsdLine.PREFIX + QolStatusFormatter.pingBody(null))
        assertEquals("DSD> Ping: ?", DsdLine.PREFIX + QolStatusFormatter.pingBody(-1))
    }

    @Test
    fun `tps reports one decimal place using the alert formatting rules`() {
        assertEquals("DSD> TPS: 12.6", DsdLine.PREFIX + QolStatusFormatter.tpsBody(12.6))
        assertEquals("DSD> TPS: 12.6", DsdLine.PREFIX + QolStatusFormatter.tpsBody(12.69))
        assertEquals("DSD> TPS: 20.0", DsdLine.PREFIX + QolStatusFormatter.tpsBody(20.0))
        assertEquals("DSD> TPS: 0.0", DsdLine.PREFIX + QolStatusFormatter.tpsBody(-4.0))
    }

    @Test
    fun `missing or non-finite tps is a question mark`() {
        assertEquals("DSD> TPS: ?", DsdLine.PREFIX + QolStatusFormatter.tpsBody(null))
        assertEquals("DSD> TPS: ?", DsdLine.PREFIX + QolStatusFormatter.tpsBody(Double.NaN))
        assertEquals("DSD> TPS: ?", DsdLine.PREFIX + QolStatusFormatter.tpsBody(Double.POSITIVE_INFINITY))
    }
}
