package com.notkeke.dsd

import com.mojang.blaze3d.platform.InputConstants
import com.notkeke.dsd.ui.DsdRootScreen
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback
import net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper
import net.minecraft.client.KeyMapping
import net.minecraft.client.gui.screens.Screen

object DsdMod : ClientModInitializer {

    private lateinit var openUiKey: KeyMapping

    override fun onInitializeClient() {
        Dsd.logger.info("[{}] initializing", Dsd.NAME)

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

        ClientTickEvents.END_CLIENT_TICK.register {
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
