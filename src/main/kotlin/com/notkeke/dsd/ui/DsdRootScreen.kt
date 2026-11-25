package com.notkeke.dsd.ui

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.DsdMod
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Entry screen for the settings UI. `DsdMod.openUi(parent)` and the ModMenu integration construct
 * this class with a parent screen, so its constructor must stay `(parent: Screen? = null)`.
 *
 * YACL is a **soft** dependency. When it is loaded, [init] immediately replaces this screen with the
 * generated YACL config screen; when it is not, the user sees one chat line and a minimal vanilla
 * screen with the same notice instead of a crash. No YACL type is referenced from this file, which is
 * what makes the class safe to load without YACL on the classpath.
 */
class DsdRootScreen(private val parentScreen: Screen? = null) : Screen(Component.literal("DSD")) {

    private var fallbackActive = false
    private var fallbackNotice: Component? = null
    private var fallbackHint: Component? = null

    override fun init() {
        val yaclLoaded = UiGuard.isYaclLoaded()

        if (UiGuard.isConfigUiAvailable(yaclLoaded)) {
            val built = runCatching {
                DsdConfigScreen.create(parentScreen, DsdMod.configStore.config)
            }.onFailure { error ->
                Dsd.logger.warn("[{}] failed to build the YACL settings screen: {}", Dsd.NAME, error.toString())
            }.getOrNull()

            if (built != null) {
                // Replaces this placeholder screen with the real config UI.
                minecraft.gui.setScreen(built)
                return
            }

            fallbackNotice = Component.translatable("dsd.notice.ui_failed")
        } else {
            fallbackNotice = Component.literal(UiGuard.MISSING_YACL_NOTICE)
            fallbackHint = Component.translatable("dsd.notice.yacl_hint")
            UiGuard.notifyMissingYacl()
        }

        showFallback()
    }

    private fun showFallback() {
        fallbackActive = true
        addRenderableWidget(
            Button.builder(Component.translatable("dsd.button.close")) { onClose() }
                .bounds(width / 2 - 60, height / 2 + 30, 120, 20)
                .build(),
        )
    }

    override fun extractRenderState(
        guiGraphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        partialTick: Float,
    ) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick)
        if (!fallbackActive) return

        guiGraphics.centeredText(font, title, width / 2, height / 2 - 60, 0xFFFFFFFF.toInt())
        fallbackNotice?.let {
            guiGraphics.centeredText(font, it, width / 2, height / 2 - 24, 0xFFFFAA00.toInt())
        }
        fallbackHint?.let {
            guiGraphics.centeredText(font, it, width / 2, height / 2 - 8, 0xFFAAAAAA.toInt())
        }
    }

    override fun onClose() {
        DsdMod.configStore.flushIfDirty()
        minecraft.gui.setScreen(parentScreen)
    }

    companion object {
        /**
         * Wired by the lead once the stats feature lands: `StatsFeature.search(name)`.
         * Until then the Search screen says "Not connected yet." and never pretends to work.
         */
        @Volatile
        var statsSearch: ((String) -> Unit)? = null

        /**
         * Wired by the lead once the stats service lands: it receives the stored API key and reports
         * the result through chat. Until then the API page shows "Not connected yet.".
         */
        @Volatile
        var keyTester: ((String) -> Unit)? = null
    }
}
