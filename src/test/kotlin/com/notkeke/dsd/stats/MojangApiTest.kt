package com.notkeke.dsd.stats

import com.notkeke.dsd.core.net.HttpResult
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class MojangApiTest {

    @Test
    fun `the session endpoint is tried first and its id is normalised`() = runBlocking {
        val fake = FakeHttp {
            HttpResult.Response(200, """{"id":"0123456789abcdef0123456789abcdef","name":"Steve"}""")
        }

        val result = MojangApi(fake).resolveUuid("Steve")

        assertEquals(MojangResponse.Found("0123456789abcdef0123456789abcdef"), result)
        assertEquals(listOf("https://api.mojang.com/users/profiles/minecraft/Steve"), fake.urls())
    }

    @Test
    fun `a dashed id is stored undashed`() = runBlocking {
        val fake = FakeHttp {
            HttpResult.Response(200, """{"id":"01234567-89ab-cdef-0123-456789abcdef","name":"Steve"}""")
        }

        assertEquals(MojangResponse.Found("0123456789abcdef0123456789abcdef"), MojangApi(fake).resolveUuid("Steve"))
    }

    @Test
    fun `a failed session lookup falls back to the services endpoint`() = runBlocking {
        val fake = FakeHttp { request ->
            if (request.url.startsWith("https://api.mojang.com")) {
                HttpResult.Response(404, "")
            } else {
                HttpResult.Response(200, """{"id":"fedcba9876543210fedcba9876543210","name":"Steve"}""")
            }
        }

        val result = MojangApi(fake).resolveUuid("Steve")

        assertEquals(MojangResponse.Found("fedcba9876543210fedcba9876543210"), result)
        assertEquals(
            listOf(
                "https://api.mojang.com/users/profiles/minecraft/Steve",
                "https://api.minecraftservices.com/minecraft/profile/lookup/name/Steve",
            ),
            fake.urls(),
        )
    }

    @Test
    fun `two not-found responses mean the user does not exist`() = runBlocking {
        val fake = FakeHttp { HttpResult.Response(404, "") }

        assertEquals(MojangResponse.NotFound, MojangApi(fake).resolveUuid("Nobody"))
        assertEquals(2, fake.requests.size)
    }

    @Test
    fun `when both requests fail at the transport level the error is surfaced`() = runBlocking {
        val fake = FakeHttp { HttpResult.TransportError("connection reset") }

        assertEquals(MojangResponse.TransportError("connection reset"), MojangApi(fake).resolveUuid("Steve"))
        assertEquals(2, fake.requests.size)
    }

    @Test
    fun `an unexpected body is treated as not found`() = runBlocking {
        val fake = FakeHttp { HttpResult.Response(200, "not json at all") }

        assertEquals(MojangResponse.NotFound, MojangApi(fake).resolveUuid("Steve"))
    }
}
