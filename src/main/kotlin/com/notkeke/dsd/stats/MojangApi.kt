package com.notkeke.dsd.stats

import com.google.gson.JsonParser
import com.notkeke.dsd.core.net.HttpClient
import com.notkeke.dsd.core.net.HttpGet
import com.notkeke.dsd.core.net.HttpResult
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

/** Outcome of the name → UUID lookup. */
sealed interface MojangResponse {

    data class Found(val uuid: String) : MojangResponse

    data object NotFound : MojangResponse

    data class TransportError(val message: String) : MojangResponse
}

/**
 * Mojang name → UUID lookup with DSD's fallback: the classic `api.mojang.com` endpoint first, then
 * `api.minecraftservices.com`. The UUID is normalised to 32 lowercase hex characters, which is both
 * what the profile parser expects and a stable cache key.
 */
class MojangApi(private val http: HttpClient) {

    suspend fun resolveUuid(name: String): MojangResponse {
        val encoded = URLEncoder.encode(name, StandardCharsets.UTF_8)
        var lastTransport: String? = null
        var sawResponse = false

        for (url in listOf(SESSION_ENDPOINT + encoded, SERVICES_ENDPOINT + encoded)) {
            when (val result = http.get(HttpGet(url))) {
                is HttpResult.TransportError -> lastTransport = result.message
                is HttpResult.Response -> {
                    sawResponse = true
                    if (result.status == 200) {
                        uuidOf(result.body)?.let { return MojangResponse.Found(it) }
                    }
                }
            }
        }

        return if (!sawResponse) {
            MojangResponse.TransportError(lastTransport ?: "request failed")
        } else {
            MojangResponse.NotFound
        }
    }

    private fun uuidOf(body: String): String? = runCatching {
        JsonParser.parseString(body)
            .takeIf { it.isJsonObject }
            ?.asJsonObject
            ?.get("id")
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
            ?.asString
            ?.replace("-", "")
            ?.lowercase()
            ?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    companion object {
        const val SESSION_ENDPOINT: String = "https://api.mojang.com/users/profiles/minecraft/"
        const val SERVICES_ENDPOINT: String = "https://api.minecraftservices.com/minecraft/profile/lookup/name/"
    }
}
