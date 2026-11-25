package com.notkeke.dsd.core.net

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI
import java.net.http.HttpClient as JdkHttpClientImpl
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration

/**
 * JDK-based implementation. Timeouts mirror DSD's `requests` configuration: 5 s connect, 15 s read.
 */
class JdkHttpClient(
    private val connectTimeout: Duration = Duration.ofSeconds(5),
    private val requestTimeout: Duration = Duration.ofSeconds(15),
) : HttpClient {

    private val client: JdkHttpClientImpl = JdkHttpClientImpl.newBuilder()
        .connectTimeout(connectTimeout)
        .followRedirects(JdkHttpClientImpl.Redirect.NORMAL)
        .build()

    override suspend fun get(request: HttpGet): HttpResult = withContext(Dispatchers.IO) {
        val builder = HttpRequest.newBuilder()
            .uri(URI.create(request.url))
            .timeout(requestTimeout)
            .header("Accept", "application/json")
            .GET()

        request.headers.forEach { (name, value) -> builder.header(name, value) }

        runCatching {
            client.send(builder.build(), HttpResponse.BodyHandlers.ofString())
        }.fold(
            onSuccess = { HttpResult.Response(it.statusCode(), it.body() ?: "") },
            onFailure = { HttpResult.TransportError(it.toString()) },
        )
    }
}
