package com.notkeke.dsd.ui

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.DsdMod
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Fallback settings screen, and the single factory every entry point goes through.
 *
 * YACL is a **soft** dependency: [create] returns the generated YACL config screen when YACL is
 * loaded, and this vanilla screen (one chat notice plus a Close button) when it is not. The class
 * itself never references a YACL type, so it is safe to load without YACL on the classpath.
 *
 * The YACL screen must be created by the caller and installed with `Gui.setScreen`, not from inside
 * `Screen.init()`: swapping screens during initialization loses to the in-flight screen change and
 * silently falls back to the parent screen (found by the in-game smoke test).
 */
class DsdRootScreen(private val parentScreen: Screen? = null) : Screen(Component.literal("DSD")) {

    private var notice: Component? = null
    private var hint: Component? = null

    override fun init() {
        if (!UiGuard.isYaclLoaded()) {
            notice = Component.literal(UiGuard.MISSING_YACL_NOTICE)
            hint = Component.translatable("dsd.notice.yacl_hint")
        }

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

        guiGraphics.centeredText(font, title, width / 2, height / 2 - 60, 0xFFFFFFFF.toInt())
        notice?.let { guiGraphics.centeredText(font, it, width / 2, height / 2 - 24, 0xFFFFAA00.toInt()) }
        hint?.let { guiGraphics.centeredText(font, it, width / 2, height / 2 - 8, 0xFFAAAAAA.toInt()) }
    }

    override fun onClose() {
        DsdMod.configStore.flushIfDirty()
        minecraft.gui.setScreen(parentScreen)
    }

    companion object {
        /**
         * Wired by the lead: `StatsFeature.search(name)`.
         */
        @Volatile
        var statsSearch: ((String) -> Unit)? = null

        /**
         * Wired by the lead: receives a candidate API key and reports the result through chat.
         */
        @Volatile
        var keyTester: ((String) -> Unit)? = null

        /**
         * Builds the screen every entry point should open: the YACL config UI when available, the
         * vanilla fallback otherwise (with the one-shot missing-YACL notice).
         */
        fun create(parent: Screen?): Screen {
            if (!UiGuard.isYaclLoaded()) {
                UiGuard.notifyMissingYacl()
                return DsdRootScreen(parent)
            }

            val built = runCatching { DsdConfigScreen.create(parent, DsdMod.configStore.config) }
                .onFailure { error ->
                    Dsd.logger.warn("[{}] failed to build the YACL settings screen: {}", Dsd.NAME, error.toString())
                }
                .getOrNull()

            return built ?: DsdRootScreen(parent)
        }
    }
}
