package com.notkeke.dsd.core.net

import com.notkeke.dsd.core.util.Clock

/**
 * Small thread-safe TTL cache with optional key normalisation and bounded size.
 *
 * Behaviour ported from DSD's `sqlite` cache: entries live for a fixed TTL, the whole cache is
 * emptied on start-up (it is in-memory here), and lookups of expired entries behave like misses.
 */
class TtlCache<K, V>(
    private val ttlMillis: Long,
    private val clock: Clock = Clock.SYSTEM,
    private val maxSize: Int = 512,
    private val normalize: (K) -> K = { it },
) {

    private class Entry<V>(val value: V, val createdAt: Long)

    private val entries = LinkedHashMap<K, Entry<V>>()

    @Synchronized
    fun get(key: K): V? {
        val normalized = normalize(key)
        val entry = entries[normalized] ?: return null
        if (expired(entry)) {
            entries.remove(normalized)
            return null
        }
        return entry.value
    }

    @Synchronized
    fun put(key: K, value: V) {
        val normalized = normalize(key)
        // Remove first so re-insertion also refreshes eviction order.
        entries.remove(normalized)
        entries[normalized] = Entry(value, clock.nowMillis())
        evictOverflow()
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }

    /** Number of live entries (expired entries are purged first). */
    val size: Int
        @Synchronized get() {
            purgeExpired()
            return entries.size
        }

    private fun expired(entry: Entry<V>): Boolean =
        clock.nowMillis() - entry.createdAt >= ttlMillis

    private fun purgeExpired() {
        val iterator = entries.values.iterator()
        while (iterator.hasNext()) {
            if (expired(iterator.next())) iterator.remove()
        }
    }

    private fun evictOverflow() {
        while (entries.size > maxSize) {
            val eldest = entries.keys.firstOrNull() ?: return
            entries.remove(eldest)
        }
    }
}
