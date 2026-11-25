package com.notkeke.dsd.ui

import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Placeholder root screen for the Phase 0 walking skeleton.
 *
 * Replaced in the UI phase by the YACL-backed screen; it stays deliberately plain so the build can
 * be validated against Minecraft 26.2 without any third-party UI dependency.
 */
class DsdRootScreen(parent: Screen? = null) : Screen(Component.literal("DSD")) {

    init {
        // Screen has no "parent" field; keeping the parameter documents the ModMenu call shape.
        @Suppress("UNUSED_VARIABLE")
        val ignored = parent
    }
}
