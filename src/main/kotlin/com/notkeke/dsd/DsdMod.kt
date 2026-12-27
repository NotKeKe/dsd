package com.notkeke.dsd

import com.mojang.blaze3d.platform.InputConstants
import com.mojang.brigadier.arguments.StringArgumentType
import com.notkeke.dsd.autofill.AutofillFeature
import com.notkeke.dsd.block.BlockFeature
import com.notkeke.dsd.core.chat.ChatBus
import com.notkeke.dsd.core.config.ConfigStore
import com.notkeke.dsd.core.net.ApiErrorMapper
import com.notkeke.dsd.core.net.HttpClient
import com.notkeke.dsd.core.net.JdkHttpClient
import com.notkeke.dsd.core.text.DsdLine
import com.notkeke.dsd.core.text.TextColor
import com.notkeke.dsd.leap.LeapFeature
import com.notkeke.dsd.mc.McChat
import com.notkeke.dsd.mc.McChatClicks
import com.notkeke.dsd.mc.McChatListener
import com.notkeke.dsd.mc.McLagDetector
import com.notkeke.dsd.mc.McLeapOverlay
import com.notkeke.dsd.qol.QolFeature
import com.notkeke.dsd.qol.QolStatusFormatter
import com.notkeke.dsd.stats.HypixelApi
import com.notkeke.dsd.stats.HypixelResponse
import com.notkeke.dsd.stats.StatsFeature
import com.notkeke.dsd.ui.DsdRootScreen
import com.notkeke.dsd.ui.OpenKeyBinding
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.minecraft.client.KeyMapping
import net.minecraft.client.gui.screens.Screen

object DsdMod : ClientModInitializer {

    /** Persisted configuration; also the single source of truth for the UI and every feature. */
    lateinit var configStore: ConfigStore
        private set

    /** Shared HTTP seam (faked in tests). */
    lateinit var httpClient: HttpClient
        private set

    /** Normalised live chat fan-out. */
    val chatBus: ChatBus = ChatBus()

    private lateinit var openUiKey: KeyMapping

    private var ticks = 0

    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /**
     * A screen opened straight from a chat command is wiped by the chat screen closing itself right
     * after the command runs, so the actual `setScreen` happens on the next client tick.
     */
    private var pendingScreen: Screen? = null
    private var pendingOpen = false

    /** Hypixel accepts any well-formed UUID; this one only exists to validate an API key. */
    private const val KEY_PROBE_UUID: String = "00000000000000000000000000000000"

    override fun onInitializeClient() {
        Dsd.logger.info("[{}] initializing", Dsd.NAME)

        configStore = ConfigStore(Dsd.configDir.resolve("config.json"))
        configStore.load()
        httpClient = JdkHttpClient()

        McChatListener.register(chatBus)
        McChatClicks.register()

        // Feature wiring: each feature owns its own listeners and never touches this class again.
        AutofillFeature.init(configStore, chatBus)
        BlockFeature.init(configStore, httpClient, chatBus)
        LeapFeature.init(configStore, chatBus)
        QolFeature.init(configStore)
        McLeapOverlay.register()
        McLagDetector.register()
        StatsFeature.init(configStore, httpClient, chatBus)

        // UI → feature callbacks (the UI does no networking itself).
        DsdRootScreen.statsSearch = { name -> ioScope.launch { StatsFeature.search(name) } }
        DsdRootScreen.keyTester = { key -> ioScope.launch { testApiKey(key) } }

        // `/dsd` opens the settings UI; `/dsd search <name>` prints stats; `/dsd tps` and
        // `/dsd ping` print the live server TPS / play-state ping.
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            dispatcher.register(
                literal("dsd").executes {
                    openUi(null)
                    1
                }.then(
                    literal("search").then(
                        argument("name", StringArgumentType.word()).executes { context ->
                            val name = StringArgumentType.getString(context, "name")
                            ioScope.launch { StatsFeature.search(name) }
                            1
                        },
                    ),
                ).then(
                    literal("tps").executes {
                        McChat.line(DsdLine.text(QolStatusFormatter.tpsBody(McLagDetector.currentTps()), TextColor.WHITE))
                        1
                    },
                ).then(
                    literal("ping").executes {
                        McChat.line(DsdLine.text(QolStatusFormatter.pingBody(McLagDetector.currentPingMs()), TextColor.WHITE))
                        1
                    },
                ),
            )
        }

        openUiKey = KeyMappingHelper.registerKeyMapping(
            KeyMapping(
                "key.dsd.open_ui",
                InputConstants.Type.KEYSYM,
                InputConstants.KEY_RSHIFT,
                KeyMapping.Category.MISC,
            ),
        )

        ClientTickEvents.END_CLIENT_TICK.register { _ ->
            ticks++
            if (pendingOpen) {
                pendingOpen = false
                val parent = pendingScreen
                pendingScreen = null
                Dsd.mc.gui.setScreen(DsdRootScreen.create(parent))
            }
            if (ticks % 20 == 0) {
                configStore.flushIfDirty()
            }
            // `options` (and therefore the key-mapping store) only exists after the client boots, so the
            // stored binding is applied on the first tick rather than in onInitializeClient.
            if (ticks == 1) {
                OpenKeyBinding.apply(configStore.config.ui.openKey)
            }
            // Dev aid: -Ddsd.debug.openUi=true opens the settings screen once, for headless smoke checks.
            if (ticks == 40 && System.getProperty("dsd.debug.openUi") != null) {
                openUi(null)
            }
            while (openUiKey.consumeClick()) {
                openUi(null)
            }
        }
    }

    /** Opens the settings UI (deferred to the next tick so a closing chat screen cannot undo it). */
    fun openUi(parent: Screen?) {
        pendingScreen = parent
        pendingOpen = true
    }

    /**
     * Validates a key without storing it: one anonymous profiles request. A 200 + `success:true`
     * answer means Hypixel accepted the key; anything else is reported with the DSD error wording.
     */
    private suspend fun testApiKey(rawKey: String) {
        val key = rawKey.trim()
        if (key.isEmpty()) {
            McChat.line(DsdLine.text("Enter a key first.", TextColor.RED))
            return
        }
        val line = when (val response = HypixelApi(httpClient).profiles(KEY_PROBE_UUID, key)) {
            is HypixelResponse.Success ->
                DsdLine.text("API key is valid.", TextColor.GREEN)

            is HypixelResponse.StatusError ->
                DsdLine.text(ApiErrorMapper.errorLine(response.status, response.cause), TextColor.RED)

            is HypixelResponse.TransportError ->
                DsdLine.text("Key check failed: ${response.message}", TextColor.RED)
        }
        McChat.line(line)
    }
}
