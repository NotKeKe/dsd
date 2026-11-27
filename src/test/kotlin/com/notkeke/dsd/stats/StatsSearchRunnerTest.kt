package com.notkeke.dsd.stats

import com.notkeke.dsd.core.config.ConfigStore
import com.notkeke.dsd.core.net.HttpResult
import com.notkeke.dsd.core.text.RichText
import com.notkeke.dsd.core.text.TextColor
import com.notkeke.dsd.support.FakeClock
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Assertions.fail
import java.nio.file.Path

/**
 * DSD announced every manual search before doing any work:
 * `DSD (StatsDisplay)> Searching for <name>...`.
 *
 * The automatic party-finder display must stay silent, and an invalid name never announces. Printing
 * goes through an injected seam, so no chat/Minecraft is involved here.
 */
class StatsSearchRunnerTest {

    private val printed = mutableListOf<List<RichText>>()
    private val uuid = "0123456789abcdef0123456789abcdef"
    private val mojangBody = """{"id":"$uuid","name":"Steve"}"""

    private val profilesBody: String by lazy {
        checkNotNull(javaClass.getResource("/fixtures/stats/profiles-full.json")).readText()
    }

    private fun lines(): List<String> = printed.flatten().map { it.plain }

    private fun colour(text: RichText, value: String): TextColor? =
        text.spans.first { it.text == value }.style.color

    private fun runner(fake: FakeHttp, key: String = "TEST-KEY-0000"): StatsSearchRunner {
        val store = ConfigStore(Path.of("build", "unused-search-runner-config.json")).also { store ->
            store.update { it.api.key = key }
        }
        return StatsSearchRunner(
            config = store,
            service = StatsService(fake, store, FakeClock()),
            print = { batch -> printed += batch },
        )
    }

    private fun happyFake(): FakeHttp = FakeHttp { request ->
        when {
            request.url.startsWith("https://api.mojang.com") -> HttpResult.Response(200, mojangBody)
            request.url.startsWith("https://api.hypixel.net") -> HttpResult.Response(200, profilesBody)
            else -> HttpResult.Response(404, "")
        }
    }

    @Test
    fun `a valid search announces before the result`() = runBlocking {
        runner(happyFake()).search("Steve")

        assertEquals(2, printed.size)
        assertEquals("DSD (StatsDisplay)> Searching for Steve...", printed[0].single().plain)
        assertEquals(8, printed[1].size)
        assertEquals("---------- Steve ----------", printed[1].first().plain)
    }

    @Test
    fun `the searching line body is white, including the player name`() = runBlocking {
        runner(happyFake()).search("Steve")

        val line = printed[0].single()
        assertEquals("DSD (StatsDisplay)> Searching for Steve...", line.plain)

        // The prefix keeps DSD's colours; only the message body changed to white.
        assertEquals(TextColor.AQUA, colour(line, "DSD"))
        assertEquals(TextColor.GRAY, colour(line, " (StatsDisplay)"))
        assertEquals(TextColor.AQUA, colour(line, "> "))

        // The body may be one span or several, but every run of it — the name included — is white.
        val body = line.spans.drop(line.spans.indexOfFirst { it.text == "> " } + 1)
        assertEquals("Searching for Steve...", body.joinToString(separator = "") { it.text })
        assertTrue(body.isNotEmpty(), "the searching line still needs its message body")
        assertTrue(
            body.all { it.style.color == TextColor.WHITE },
            "the whole body is white, including the name, but was ${body.map { it.style.color }}",
        )
    }

    @Test
    fun `the searching line comes before an api error`() = runBlocking {
        val fake = FakeHttp { request ->
            if (request.url.startsWith("https://api.mojang.com")) {
                HttpResult.Response(200, mojangBody)
            } else {
                HttpResult.Response(401, """{"success":false}""")
            }
        }

        runner(fake).search("Steve")

        assertEquals(
            listOf(
                "DSD (StatsDisplay)> Searching for Steve...",
                "DSD (StatsDisplay)> Hypixel API error: 401 (Invalid API key)",
            ),
            lines(),
        )
    }

    @Test
    fun `exactly one searching line per search`() = runBlocking {
        runner(happyFake()).search("Steve")

        assertEquals(1, lines().count { it.startsWith("DSD (StatsDisplay)> Searching for ") })
    }

    @Test
    fun `an invalid name prints only the validation error and does no work`() = runBlocking {
        val fake = FakeHttp { fail<HttpResult>("no request expected for an invalid name") }

        runner(fake).search("  x  ")

        assertEquals(listOf("DSD (StatsDisplay)> That is not a valid player name."), lines())
        assertTrue(fake.requests.isEmpty())
        assertFalse(lines().any { it.contains("Searching for") })
    }

    @Test
    fun `the party-finder display path never announces`() = runBlocking {
        runner(happyFake()).display("Steve")

        assertEquals(1, printed.size)
        assertEquals(8, printed.single().size)
        assertTrue(lines().none { it.contains("Searching for") })
    }
}
