package com.notkeke.dsd.support

import com.notkeke.dsd.core.util.Clock

/** Deterministic clock for tests: advance it explicitly instead of sleeping. */
class FakeClock(var now: Long = 1_000L) : Clock {
    override fun nowMillis(): Long = now

    fun advance(millis: Long) {
        now += millis
    }
}
