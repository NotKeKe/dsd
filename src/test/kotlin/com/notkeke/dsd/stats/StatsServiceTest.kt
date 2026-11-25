package com.notkeke.dsd.stats

import com.notkeke.dsd.core.config.ConfigStore
import com.notkeke.dsd.core.net.HttpResult
import com.notkeke.dsd.support.FakeClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Path

/**
 * Lookup pipeline: name → UUID → Hypixel profiles, with the TTL cache and single-flight rules from
 * `docs/spec/stats.md` §2, and the exact §8 error strings. No network: every request goes through the
 * fake client.
 */
class StatsServiceTest {

    private val fakeKey = "TEST-KEY-0000"
    private val uuid = "0123456789abcdef0123456789abcdef"
    private val mojangBody = """{"id":"$uuid","name":"Steve"}"""
    private val clock = FakeClock()

    private val profilesBody: String by lazy {
        checkNotNull(javaClass.getResource("/fixtures/stats/profiles-full.json")).readText()
    }

    private fun store(key: String = fakeKey, ttlSeconds: Int = 180): ConfigStore =
        ConfigStore(Path.of("build", "unused-stats-service-config.json")).also { store ->
            store.update {
                it.api.key = key
                it.api.cacheTtlSeconds = ttlSeconds
            }
        }

    private fun service(fake: FakeHttp, key: String = fakeKey, ttlSeconds: Int = 180): StatsService =
        StatsService(fake, store(key, ttlSeconds), clock)

    private fun happyFake(): FakeHttp = FakeHttp { request ->
        when {
            request.url.startsWith("https://api.mojang.com") -> HttpResult.Response(200, mojangBody)
            request.url.startsWith("https://api.hypixel.net") -> HttpResult.Response(200, profilesBody)
            else -> HttpResult.Response(404, "")
        }
    }

    private fun hypixelRequests(fake: FakeHttp): Int =
        fake.requests.count { it.url.startsWith("https://api.hypixel.net") }

    private fun mojangRequests(fake: FakeHttp): Int =
        fake.requests.count { it.url.startsWith("https://api.mojang.com") }

    @Test
    fun `without an api key nothing is requested and the exact DSD line is returned`() = runBlocking {
        val fake = happyFake()

        val result = service(fake, key = "").lookup("Steve")

        assertEquals(ParseResult.Failure("No API key set. Set it in /dsd -> API."), result)
        assertTrue(fake.requests.isEmpty())
    }

    @Test
    fun `an unknown player reports Cannot find user`() = runBlocking {
        val fake = FakeHttp { HttpResult.Response(404, "") }

        assertEquals(ParseResult.Failure("Cannot find user Steve"), service(fake).lookup("Steve"))
        assertEquals(2, fake.requests.size) // both Mojang endpoints were tried
    }

    @Test
    fun `a successful lookup parses the selected profile`() = runBlocking {
        val fake = happyFake()

        val stats = (service(fake).lookup("Steve") as ParseResult.Success).value

        assertEquals("Steve", stats.name)
        assertEquals(LevelProgress(50, 50.0), stats.catacombs)
        assertEquals(1234L, stats.secrets)
        assertEquals(1234L, stats.magicalPower)
    }

    @Test
    fun `the api key is sent in the API-Key header`() = runBlocking {
        val fake = happyFake()

        service(fake).lookup("Steve")

        val request = fake.requests.first { it.url.startsWith("https://api.hypixel.net") }
        assertEquals(fakeKey, request.headers["API-Key"])
        assertEquals("https://api.hypixel.net/v2/skyblock/profiles?uuid=$uuid", request.url)
    }

    @Test
    fun `an invalid key maps to the documented error line`() = runBlocking {
        val fake = FakeHttp { request ->
            if (request.url.startsWith("https://api.mojang.com")) {
                HttpResult.Response(200, mojangBody)
            } else {
                HttpResult.Response(401, """{"success":false}""")
            }
        }

        assertEquals(
            ParseResult.Failure("Hypixel API error: 401 (Invalid API key)"),
            service(fake).lookup("Steve"),
        )
    }

    @Test
    fun `rate limiting uses Hypixels cause when present`() = runBlocking {
        val fake = FakeHttp { request ->
            if (request.url.startsWith("https://api.mojang.com")) {
                HttpResult.Response(200, mojangBody)
            } else {
                HttpResult.Response(429, """{"success":false,"cause":"slow down"}""")
            }
        }

        assertEquals(
            ParseResult.Failure("Hypixel API error: 429 (slow down)"),
            service(fake).lookup("Steve"),
        )
        // No retry storm: the single request is all we allow.
        assertEquals(1, hypixelRequests(fake))
    }

    @Test
    fun `rate limiting without a cause uses the default text`() = runBlocking {
        val fake = FakeHttp { request ->
            if (request.url.startsWith("https://api.mojang.com")) {
                HttpResult.Response(200, mojangBody)
            } else {
                HttpResult.Response(429, """{"success":false}""")
            }
        }

        assertEquals(
            ParseResult.Failure("Hypixel API error: 429 (Rate limit exceeded)"),
            service(fake).lookup("Steve"),
        )
    }

    @Test
    fun `server errors use the default cause`() = runBlocking {
        val fake = FakeHttp { request ->
            if (request.url.startsWith("https://api.mojang.com")) {
                HttpResult.Response(200, mojangBody)
            } else {
                HttpResult.Response(503, "")
            }
        }

        assertEquals(
            ParseResult.Failure("Hypixel API error: 503 (Hypixel server error)"),
            service(fake).lookup("Steve"),
        )
    }

    @Test
    fun `a 200 body with success false is an error`() = runBlocking {
        val fake = FakeHttp { request ->
            if (request.url.startsWith("https://api.mojang.com")) {
                HttpResult.Response(200, mojangBody)
            } else {
                HttpResult.Response(200, """{"success":false,"cause":"Something broke"}""")
            }
        }

        assertEquals(
            ParseResult.Failure("Hypixel API error: 200 (Something broke)"),
            service(fake).lookup("Steve"),
        )
    }

    @Test
    fun `transport failures map to the processing error`() = runBlocking {
        val fake = FakeHttp { request ->
            if (request.url.startsWith("https://api.mojang.com")) {
                HttpResult.Response(200, mojangBody)
            } else {
                HttpResult.TransportError("connection reset")
            }
        }

        assertEquals(
            ParseResult.Failure("Error processing Steve: connection reset"),
            service(fake).lookup("Steve"),
        )
    }

    @Test
    fun `a mojang transport failure maps to the processing error`() = runBlocking {
        val fake = FakeHttp { HttpResult.TransportError("dns failure") }

        assertEquals(
            ParseResult.Failure("Error processing Steve: dns failure"),
            service(fake).lookup("Steve"),
        )
    }

    @Test
    fun `uuid and profiles are cached for the configured ttl`() = runBlocking {
        val fake = happyFake()
        val service = service(fake)

        service.lookup("Steve")
        clock.advance(179_999)
        service.lookup("Steve")

        assertEquals(1, mojangRequests(fake))
        assertEquals(1, hypixelRequests(fake))
    }

    @Test
    fun `the cache expires at the configured ttl`() = runBlocking {
        val fake = happyFake()
        val service = service(fake)

        service.lookup("Steve")
        clock.advance(180_000)
        service.lookup("Steve")

        assertEquals(2, mojangRequests(fake))
        assertEquals(2, hypixelRequests(fake))
    }

    @Test
    fun `cache keys are case-insensitive`() = runBlocking {
        val fake = happyFake()
        val service = service(fake)

        service.lookup("Steve")
        val second = (service.lookup("steve") as ParseResult.Success).value

        assertEquals(1, hypixelRequests(fake))
        assertEquals("steve", second.name)
    }

    @Test
    fun `concurrent lookups for the same uuid issue a single profiles request`() = runBlocking {
        val started = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val fake = FakeHttp { request ->
            when {
                request.url.startsWith("https://api.mojang.com") -> HttpResult.Response(200, mojangBody)
                request.url.startsWith("https://api.hypixel.net") -> {
                    started.complete(Unit)
                    release.await()
                    HttpResult.Response(200, profilesBody)
                }

                else -> HttpResult.Response(404, "")
            }
        }
        val service = service(fake)

        val first = async(Dispatchers.Default) { service.lookup("Steve") }
        started.await()
        val others = (1..4).map { async(Dispatchers.Default) { service.lookup("Steve") } }
        release.complete(Unit)
        val results = (listOf(first) + others).awaitAll()

        assertTrue(results.all { it is ParseResult.Success })
        assertEquals(1, hypixelRequests(fake))
    }
}
