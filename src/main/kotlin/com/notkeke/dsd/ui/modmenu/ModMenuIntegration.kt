package com.notkeke.dsd.ui.modmenu

import com.notkeke.dsd.ui.DsdRootScreen
import com.terraformersmc.modmenu.api.ConfigScreenFactory
import com.terraformersmc.modmenu.api.ModMenuApi
import net.minecraft.client.gui.screens.Screen

/**
 * ModMenu entry point: adds the "Configure" button to the mod list.
 *
 * ModMenu itself is optional; this class is only loaded when ModMenu is installed and its
 * `modmenu` entrypoint is declared in `fabric.mod.json` (lead-owned). The screen it opens degrades
 * gracefully when YACL is absent, so no availability check is needed here beyond that.
 */
object ModMenuIntegration : ModMenuApi {

    override fun getModConfigScreenFactory(): ConfigScreenFactory<Screen> =
        ConfigScreenFactory { parent -> DsdRootScreen.create(parent) }
}
