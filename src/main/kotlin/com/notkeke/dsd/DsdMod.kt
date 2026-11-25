package com.notkeke.dsd

import com.mojang.blaze3d.platform.InputConstants
import com.notkeke.dsd.autofill.AutofillFeature
import com.notkeke.dsd.block.BlockFeature
import com.notkeke.dsd.core.chat.ChatBus
import com.notkeke.dsd.core.config.ConfigStore
import com.notkeke.dsd.core.net.HttpClient
import com.notkeke.dsd.core.net.JdkHttpClient
import com.notkeke.dsd.leap.LeapFeature
import com.notkeke.dsd.mc.McChatListener
import com.notkeke.dsd.mc.McLeapOverlay
import com.notkeke.dsd.ui.DsdRootScreen
import com.notkeke.dsd.ui.OpenKeyBinding
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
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

    override fun onInitializeClient() {
        Dsd.logger.info("[{}] initializing", Dsd.NAME)

        configStore = ConfigStore(Dsd.configDir.resolve("config.json"))
        configStore.load()
        httpClient = JdkHttpClient()

        McChatListener.register(chatBus)

        // Feature wiring: each feature owns its own listeners and never touches this class again.
        AutofillFeature.init(configStore, chatBus)
        BlockFeature.init(configStore, httpClient, chatBus)
        LeapFeature.init(configStore, chatBus)
        McLeapOverlay.register()

        // The only entry point the user needs: `/dsd` opens the settings UI.
        ClientCommandRegistrationCallback.EVENT.register { dispatcher, _ ->
            dispatcher.register(
                literal("dsd").executes {
                    openUi(null)
                    1
                },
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
        // The stored binding wins over the default above (rebinding in General must survive a restart).
        OpenKeyBinding.apply(configStore.config.ui.openKey)

        ClientTickEvents.END_CLIENT_TICK.register { _ ->
            ticks++
            if (ticks % 20 == 0) {
                configStore.flushIfDirty()
            }
            while (openUiKey.consumeClick()) {
                openUi(null)
            }
        }
    }

    /** Opens the settings UI, optionally with a parent screen (used by ModMenu later). */
    fun openUi(parent: Screen?) {
        Dsd.mc.gui.setScreen(DsdRootScreen(parent))
    }
}
