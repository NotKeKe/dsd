package com.notkeke.dsd.stats

import com.google.gson.JsonParser
import com.notkeke.dsd.core.net.HttpClient
import com.notkeke.dsd.core.net.HttpGet
import com.notkeke.dsd.core.net.HttpResult

/** Outcome of the profiles request, before the player name is known. */
sealed interface HypixelResponse {

    data class Success(val body: String) : HypixelResponse

    /** Non-200 status, or a 200 body with `"success": false`. */
    data class StatusError(val status: Int, val cause: String?) : HypixelResponse

    data class TransportError(val message: String) : HypixelResponse
}

/**
 * Hypixel API v2 `skyblock/profiles` over the injected [HttpClient].
 *
 * It only reports status/body: the exact DSD error text is produced by [StatsService] through
 * `core/net/ApiErrorMapper`, so a 429 or a `success:false` body is an error rather than a success.
 */
class HypixelApi(private val http: HttpClient) {

    suspend fun profiles(uuid: String, apiKey: String): HypixelResponse {
        val request = HttpGet(
            url = "$BASE_URL?uuid=$uuid",
            headers = mapOf(API_KEY_HEADER to apiKey),
        )
        return when (val result = http.get(request)) {
            is HttpResult.TransportError -> HypixelResponse.TransportError(result.message)
            is HttpResult.Response -> toResponse(result)
        }
    }

    private fun toResponse(result: HttpResult.Response): HypixelResponse {
        if (result.status != 200) {
            return HypixelResponse.StatusError(result.status, causeOf(result.body))
        }
        val success = runCatching { JsonParser.parseString(result.body) }.getOrNull()
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?.get("success")
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isBoolean }
            ?.asBoolean
        if (success == false) {
            return HypixelResponse.StatusError(result.status, causeOf(result.body))
        }
        return HypixelResponse.Success(result.body)
    }

    /** Hypixel's `cause` field, when the body carries one. */
    private fun causeOf(body: String): String? = runCatching {
        JsonParser.parseString(body)
            .takeIf { it.isJsonObject }
            ?.asJsonObject
            ?.get("cause")
            ?.takeIf { it.isJsonPrimitive && it.asJsonPrimitive.isString }
            ?.asString
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
    }.getOrNull()

    companion object {
        const val BASE_URL: String = "https://api.hypixel.net/v2/skyblock/profiles"
        const val API_KEY_HEADER: String = "API-Key"
    }
}
