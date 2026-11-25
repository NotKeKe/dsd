package com.notkeke.dsd.stats

import com.notkeke.dsd.core.net.HttpResult
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class HypixelApiTest {

    private val uuid = "0123456789abcdef0123456789abcdef"

    @Test
    fun `the API key header and profiles URL are used`() = runBlocking {
        val fake = FakeHttp { HttpResult.Response(200, """{"success":true,"profiles":[]}""") }

        HypixelApi(fake).profiles(uuid, "TEST-KEY-0000")

        val request = fake.requests.single()
        assertEquals("https://api.hypixel.net/v2/skyblock/profiles?uuid=$uuid", request.url)
        assertEquals("TEST-KEY-0000", request.headers["API-Key"])
    }

    @Test
    fun `a 200 success body is passed through`() = runBlocking {
        val body = """{"success":true,"profiles":[{"selected":true}]}"""
        val fake = FakeHttp { HttpResult.Response(200, body) }

        assertEquals(HypixelResponse.Success(body), HypixelApi(fake).profiles(uuid, "TEST-KEY-0000"))
    }

    @Test
    fun `an error status carries the cause from the body`() = runBlocking {
        val fake = FakeHttp { HttpResult.Response(403, """{"success":false,"cause":"Forbidden"}""") }

        assertEquals(HypixelResponse.StatusError(403, "Forbidden"), HypixelApi(fake).profiles(uuid, "TEST-KEY-0000"))
    }

    @Test
    fun `an error status without a cause leaves it to the error mapper`() = runBlocking {
        val fake = FakeHttp { HttpResult.Response(500, """{"success":false}""") }

        assertEquals(HypixelResponse.StatusError(500, null), HypixelApi(fake).profiles(uuid, "TEST-KEY-0000"))
    }

    @Test
    fun `a 200 with success false is an error, not a success`() = runBlocking {
        val fake = FakeHttp { HttpResult.Response(200, """{"success":false,"cause":"Something broke"}""") }

        assertEquals(
            HypixelResponse.StatusError(200, "Something broke"),
            HypixelApi(fake).profiles(uuid, "TEST-KEY-0000"),
        )
    }

    @Test
    fun `transport failures are surfaced`() = runBlocking {
        val fake = FakeHttp { HttpResult.TransportError("connection reset") }

        assertEquals(HypixelResponse.TransportError("connection reset"), HypixelApi(fake).profiles(uuid, "TEST-KEY-0000"))
    }
}
