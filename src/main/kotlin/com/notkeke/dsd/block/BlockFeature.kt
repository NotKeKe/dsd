package com.notkeke.dsd.block

import com.google.gson.JsonParser
import com.notkeke.dsd.Dsd
import com.notkeke.dsd.core.chat.ChatBus
import com.notkeke.dsd.core.chat.ChatEvent
import com.notkeke.dsd.core.config.BlockKickMode
import com.notkeke.dsd.core.config.ConfigStore
import com.notkeke.dsd.core.net.HttpClient
import com.notkeke.dsd.core.net.HttpGet
import com.notkeke.dsd.core.net.HttpResult
import com.notkeke.dsd.core.net.TtlCache
import com.notkeke.dsd.mc.McChat
import com.notkeke.dsd.mc.McChatClicks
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
 * Block-list enforcement: on a party-finder join in manual or auto mode, resolve the joiner through
 * Mojang and look them up in the live block list. Auto mode announces the kick in party chat and
 * kicks 5 ticks later. Manual mode only prints a clickable chat notice; clicking HERE sends the
 * optional kick line and runs the kick 5 ticks later. Off mode returns before any lookup.
 *
 * Lookups run off the client thread (single-thread executor) and successful resolutions are cached
 * with [TtlCache]. Failures are logged, treated as "not blocked" and deliberately not cached, so a
 * Mojang blip cannot mark a blocked player as safe for minutes. No exception reaches the chat bus.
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

    fun init(config: ConfigStore, http: HttpClient, chatBus: ChatBus) =
        init(config, http, chatBus, Instant::now)

    /** Test seam: the time source is injected so enforcement never calls `Instant.now()` itself. */
    fun init(config: ConfigStore, http: HttpClient, chatBus: ChatBus, now: () -> Instant) {
        chatBus.subscribe { routed ->
            val join = routed.events.filterIsInstance<ChatEvent.PartyFinderJoin>().firstOrNull()
                ?: return@subscribe
            val block = config.config.block
            if (block.kickMode == BlockKickMode.OFF || block.entries.isEmpty()) return@subscribe
            onPartyFinderJoin(config, http, join.playerName, now)
        }
        Dsd.logger.info("[DSD] block-list auto-kick registered")
    }

    private fun onPartyFinderJoin(
        config: ConfigStore,
        http: HttpClient,
        playerName: String,
        now: () -> Instant,
    ) {
        val name = playerName.trim()
        if (name.isEmpty()) return
        if (isLocalPlayer(name)) return
        if (config.config.block.kickMode == BlockKickMode.OFF) return
        if (config.config.block.entries.isEmpty()) return

        val cached = uuidCache.get(name)
        if (cached != null) {
            runCatching { enforce(config, name, cached, now()) }
                .onFailure { logger.warn("[DSD] block-list enforcement failed for {}", name, it) }
            return
        }

        lookupExecutor.execute {
            val uuid = runCatching { runBlocking { resolveUuid(http, name) } }
                .onFailure { logger.warn("[DSD] block-list UUID lookup failed for {}", name, it) }
                .getOrNull()
            if (uuid == null) {
                // Do not cache a miss: the player must be checked again on the next join.
                logger.debug("[DSD] block-list lookup found no UUID for {}; treating as not blocked", name)
                return@execute
            }
            uuidCache.put(name, uuid)
            Dsd.mc.execute {
                runCatching { enforce(config, name, uuid, now()) }
                    .onFailure { logger.warn("[DSD] block-list enforcement failed for {}", name, it) }
            }
        }
    }

    private fun enforce(config: ConfigStore, playerName: String, uuid: String, now: Instant) {
        val block = config.config.block
        if (block.kickMode == BlockKickMode.OFF || block.entries.isEmpty()) return
        if (isLocalPlayer(playerName)) return

        val entry = BlockList(block.entries).find(byUuid = uuid) ?: return

        val plan = AutoKickPlanner.plan(
            playerName = playerName,
            localPlayerName = McLocalPlayer.name,
            entry = entry,
            mode = block.kickMode,
            sendKickLine = block.sendKickLine,
            informReason = block.informReason,
            now = now,
        ) ?: return

        when (plan) {
            is KickPlan.Auto -> {
                plan.message?.let { McChat.sendCommand("pc $it") }
                McScheduler.afterTicks(KICK_DELAY_TICKS) { McChat.sendCommand(plan.kickCommand) }
            }
            is KickPlan.Manual -> {
                McChatClicks.arm(plan.clickId) {
                    plan.message?.let { McChat.sendCommand("pc $it") }
                    McScheduler.afterTicks(KICK_DELAY_TICKS) { McChat.sendCommand(plan.kickCommand) }
                }
                McChat.line(plan.notice)
            }
        }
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
