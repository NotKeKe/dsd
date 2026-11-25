package com.notkeke.dsd.stats

import com.notkeke.dsd.core.config.ConfigStore
import com.notkeke.dsd.core.net.ApiErrorMapper
import com.notkeke.dsd.core.net.HttpClient
import com.notkeke.dsd.core.net.TtlCache
import com.notkeke.dsd.core.util.Clock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The whole stats lookup pipeline: name → UUID → Hypixel profiles → [PlayerDungeonStats].
 *
 * * both responses are cached in a [TtlCache] for `api.cacheTtlSeconds`, keyed case-insensitively;
 * * concurrent lookups for one UUID share a single in-flight request (single flight);
 * * a 429 or any other failure is reported once, never retried in a loop;
 * * every failure is a [ParseResult.Failure] carrying the exact DSD chat text (no prefix), so nothing
 *   escapes as an exception and a chat handler can simply print the line.
 */
class StatsService(
    http: HttpClient,
    private val config: ConfigStore,
    private val clock: Clock = Clock.SYSTEM,
) {

    private val mojang = MojangApi(http)
    private val hypixel = HypixelApi(http)

    private val lock = Mutex()
    private val inFlight = mutableMapOf<String, CompletableDeferred<HypixelResponse>>()

    private var cacheTtlMillis: Long = -1L
    private var uuidCache: TtlCache<String, String> = newCache()
    private var profilesCache: TtlCache<String, String> = newCache()

    /** Looks one player up, serving both the profile body and the UUID from cache when possible. */
    suspend fun lookup(rawName: String): ParseResult<PlayerDungeonStats> {
        ensureCaches()
        val name = rawName.trim()
        val apiKey = config.config.api.key.trim()
        if (apiKey.isEmpty()) return ParseResult.Failure(NO_API_KEY)
        if (name.isEmpty()) return ParseResult.Failure("Cannot find user $name")

        val uuid = when (val resolved = resolveUuid(name)) {
            is ParseResult.Success -> resolved.value
            is ParseResult.Failure -> return resolved
        }

        return when (val response = fetchProfiles(uuid, apiKey)) {
            is HypixelResponse.Success -> ProfileParser.parse(response.body, uuid, name)
            is HypixelResponse.StatusError -> ParseResult.Failure(ApiErrorMapper.errorLine(response.status, response.cause))
            is HypixelResponse.TransportError -> ParseResult.Failure("Error processing $name: ${response.message}")
        }
    }

    /** Drops both in-memory caches (used by tests and by the UI's "test key" button). */
    fun clearCaches() {
        uuidCache.clear()
        profilesCache.clear()
    }

    private suspend fun resolveUuid(name: String): ParseResult<String> {
        uuidCache.get(name)?.let { return ParseResult.Success(it) }
        return when (val response = mojang.resolveUuid(name)) {
            is MojangResponse.Found -> {
                uuidCache.put(name, response.uuid)
                ParseResult.Success(response.uuid)
            }

            MojangResponse.NotFound -> ParseResult.Failure("Cannot find user $name")
            is MojangResponse.TransportError -> ParseResult.Failure("Error processing $name: ${response.message}")
        }
    }

    /**
     * Single-flight per UUID: the first caller performs the request, the others await its result. The
     * body is cached before the shared job completes, so a late caller does not start a second one.
     */
    private suspend fun fetchProfiles(uuid: String, apiKey: String): HypixelResponse {
        profilesCache.get(uuid)?.let { return HypixelResponse.Success(it) }

        var owner = false
        val pending = lock.withLock {
            inFlight[uuid] ?: CompletableDeferred<HypixelResponse>().also { created ->
                owner = true
                inFlight[uuid] = created
            }
        }

        if (!owner) return pending.await()

        try {
            val response = hypixel.profiles(uuid, apiKey)
            if (response is HypixelResponse.Success) {
                profilesCache.put(uuid, response.body)
            }
            pending.complete(response)
        } catch (error: Throwable) {
            // A cancelled/aborted owner must not leave waiters hanging; surface a transport error.
            pending.complete(HypixelResponse.TransportError(error.message ?: "request failed"))
            throw error
        } finally {
            lock.withLock { inFlight.remove(uuid) }
        }

        return pending.await()
    }

    private fun ensureCaches() {
        val ttl = config.config.api.cacheTtlSeconds.coerceAtLeast(1).toLong() * 1_000L
        if (ttl == cacheTtlMillis) return
        cacheTtlMillis = ttl
        uuidCache = newCache()
        profilesCache = newCache()
    }

    private fun newCache(): TtlCache<String, String> = TtlCache(
        ttlMillis = if (cacheTtlMillis > 0) cacheTtlMillis else DEFAULT_TTL_MILLIS,
        clock = clock,
        normalize = { it.lowercase() },
    )

    companion object {
        const val NO_API_KEY: String = "No API key set. Set it in /dsd -> API."

        private const val DEFAULT_TTL_MILLIS: Long = 180_000L
    }
}
