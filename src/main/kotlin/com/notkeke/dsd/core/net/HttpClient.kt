package com.notkeke.dsd.core.net

/** A simple GET request description. */
data class HttpGet(
    val url: String,
    val headers: Map<String, String> = emptyMap(),
)

/** Transport-level result of a request: callers decide what a given status means. */
sealed interface HttpResult {

    data class Response(val status: Int, val body: String) : HttpResult

    data class TransportError(val message: String) : HttpResult
}

/**
 * Seam for all outgoing HTTP, so features can be tested with a fake and never touch the network.
 */
interface HttpClient {
    suspend fun get(request: HttpGet): HttpResult
}
