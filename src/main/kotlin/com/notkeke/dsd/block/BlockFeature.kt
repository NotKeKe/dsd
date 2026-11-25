package com.notkeke.dsd.block

import com.google.gson.JsonParser
import com.notkeke.dsd.Dsd
import com.notkeke.dsd.core.chat.ChatBus
import com.notkeke.dsd.core.chat.ChatEvent
import com.notkeke.dsd.core.config.ConfigStore
import com.notkeke.dsd.core.net.HttpClient
import com.notkeke.dsd.core.net.HttpGet
import com.notkeke.dsd.core.net.HttpResult
import com.notkeke.dsd.core.net.TtlCache
import com.notkeke.dsd.mc.McChat
import com.notkeke.dsd.mc.McLocalPlayer
import com.notkeke.dsd.mc.McScheduler
import kotlinx.coroutines.runBlocking
import org.slf4j.LoggerFactory
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.time.Instant
import java.util.Locale
import java.util.concurrent.Executors

/**
 * Block-list enforcement: on a party-finder join, resolve the joiner through Mojang, look them up in
 * the live block list, announce the kick in party chat and kick 5 ticks later.
 *
 * Lookups run off the client thread (single-thread executor) and are cached with [TtlCache]; a
 * lookup failure is logged and treated as "not blocked", except that it never lets an exception
 * reach the chat bus.
 */
object BlockFeature {

    private const val MOJANG_PROFILE = "https://api.mojang.com/users/profiles/minecraft/"
    private const val MOJANG_LOOKUP = "https://api.minecraftservices.com/minecraft/profile/lookup/name/"

    private const val UUID_CACHE_TTL_MS = 180_000L
    private const val KICK_DELAY_TICKS = 5

    private val logger = LoggerFactory.getLogger(BlockFeature::class.java)

    private val lookupExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "dsd-block-lookup").apply { isDaemon = true }
    }

    private val uuidCache = TtlCache<String, String>(
        ttlMillis = UUID_CACHE_TTL_MS,
        normalize = { it.trim().lowercase(Locale.ROOT) },
    )

    fun init(config: ConfigStore, http: HttpClient, chatBus: ChatBus) {
        chatBus.subscribe { routed ->
            val join = routed.events.filterIsInstance<ChatEvent.PartyFinderJoin>().firstOrNull()
                ?: return@subscribe
            if (!config.config.block.autoKick) return@subscribe
            onPartyFinderJoin(config, http, join.playerName)
        }
        Dsd.logger.info("[DSD] block-list auto-kick registered")
    }

    private fun onPartyFinderJoin(config: ConfigStore, http: HttpClient, playerName: String) {
        val name = playerName.trim()
        if (name.isEmpty()) return
        if (isLocalPlayer(name)) return

        val cached = uuidCache.get(name)
        if (cached != null) {
            enforce(config, name, cached.ifEmpty { null })
            return
        }

        lookupExecutor.execute {
            val uuid = runCatching { runBlocking { resolveUuid(http, name) } }
                .onFailure { logger.warn("[DSD] block-list UUID lookup failed for {}", name, it) }
                .getOrNull()
            // Cache the miss too, so an unresolved player does not hammer Mojang every join.
            uuidCache.put(name, uuid.orEmpty())
            Dsd.mc.execute { enforce(config, name, uuid) }
        }
    }

    private fun enforce(config: ConfigStore, playerName: String, uuid: String?) {
        val block = config.config.block
        if (!block.autoKick) return
        if (isLocalPlayer(playerName)) return
        // A Mojang failure means "not blocked" (spec); only a resolved UUID can match the list.
        val resolvedUuid = uuid ?: return
        val entry = BlockList(block.entries).find(byUuid = resolvedUuid) ?: return

        val plan = AutoKickPlanner.plan(
            playerName = playerName,
            localPlayerName = McLocalPlayer.name,
            entry = entry,
            autoKick = block.autoKick,
            sendKickLine = block.sendKickLine,
            informReason = block.informReason,
            now = Instant.now(),
        ) ?: return

        plan.message?.let { McChat.sendCommand("pc $it") }
        McScheduler.afterTicks(KICK_DELAY_TICKS) { McChat.sendCommand(plan.kickCommand) }
    }

    private fun isLocalPlayer(name: String): Boolean =
        McLocalPlayer.name?.equals(name, ignoreCase = true) == true

    private suspend fun resolveUuid(http: HttpClient, name: String): String? {
        val encoded = URLEncoder.encode(name, StandardCharsets.UTF_8)
        return requestUuid(http, MOJANG_PROFILE + encoded)
            ?: requestUuid(http, MOJANG_LOOKUP + encoded)
    }

    private suspend fun requestUuid(http: HttpClient, url: String): String? {
        val result = http.get(HttpGet(url))
        if (result !is HttpResult.Response || result.status !in 200..299) return null

        val root = runCatching { JsonParser.parseString(result.body) }.getOrNull()
            ?.takeIf { it.isJsonObject }
            ?.asJsonObject
            ?: return null

        val id = root.get("id") ?: return null
        if (!id.isJsonPrimitive || !id.asJsonPrimitive.isString) return null
        return id.asString.trim().ifEmpty { null }
    }
}
