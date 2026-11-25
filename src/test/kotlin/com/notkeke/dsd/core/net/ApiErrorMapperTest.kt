package com.notkeke.dsd.core.net

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ApiErrorMapperTest {

    @Test
    fun `invalid api key is explained`() {
        assertEquals("Hypixel API error: 401 (Invalid API key)", ApiErrorMapper.errorLine(401, null))
        assertEquals("Hypixel API error: 403 (Invalid API key)", ApiErrorMapper.errorLine(403, null))
    }

    @Test
    fun `rate limiting is explained`() {
        assertEquals("Hypixel API error: 429 (Rate limit exceeded)", ApiErrorMapper.errorLine(429, null))
    }

    @Test
    fun `server errors are explained`() {
        assertEquals("Hypixel API error: 500 (Hypixel server error)", ApiErrorMapper.errorLine(500, null))
        assertEquals("Hypixel API error: 503 (Hypixel server error)", ApiErrorMapper.errorLine(503, null))
    }

    @Test
    fun `a cause from the response body wins over the default`() {
        assertEquals("Hypixel API error: 429 (slow down)", ApiErrorMapper.errorLine(429, "slow down"))
        assertEquals("Hypixel API error: 403 (Forbidden)", ApiErrorMapper.errorLine(403, "Forbidden"))
    }

    @Test
    fun `unknown statuses keep the raw code without inventing a cause`() {
        assertEquals("Hypixel API error: 418", ApiErrorMapper.errorLine(418, null))
        assertNull(ApiErrorMapper.defaultCause(418))
    }

    @Test
    fun `blank causes are treated as missing`() {
        assertEquals("Hypixel API error: 500 (Hypixel server error)", ApiErrorMapper.errorLine(500, "  "))
        assertEquals("Hypixel API error: 418", ApiErrorMapper.errorLine(418, ""))
    }
}
