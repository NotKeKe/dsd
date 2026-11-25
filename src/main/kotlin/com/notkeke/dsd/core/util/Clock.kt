package com.notkeke.dsd.core.util

/**
 * Injected time source so that TTL/caching logic is testable without sleeping.
 */
fun interface Clock {
    /** Monotonic milliseconds. */
    fun nowMillis(): Long

    companion object {
        val SYSTEM: Clock = Clock { System.nanoTime() / 1_000_000L }
    }
}
