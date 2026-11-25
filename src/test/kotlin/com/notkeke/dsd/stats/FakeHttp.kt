package com.notkeke.dsd.stats

import com.notkeke.dsd.core.net.HttpClient
import com.notkeke.dsd.core.net.HttpGet
import com.notkeke.dsd.core.net.HttpResult
import java.util.concurrent.CopyOnWriteArrayList

/** Records every request and lets each test answer it without touching the network. */
internal class FakeHttp(private val handler: suspend (HttpGet) -> HttpResult) : HttpClient {

    val requests: MutableList<HttpGet> = CopyOnWriteArrayList()

    fun urls(): List<String> = requests.map { it.url }

    override suspend fun get(request: HttpGet): HttpResult {
        requests += request
        return handler(request)
    }
}
