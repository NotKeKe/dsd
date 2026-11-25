package com.notkeke.dsd.ui

import com.mojang.blaze3d.platform.InputConstants
import com.notkeke.dsd.Dsd
import com.notkeke.dsd.DsdMod
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.KeyEvent
import net.minecraft.network.chat.Component

/**
 * Click-to-bind capture screen for `ui.openKey`.
 *
 * The user presses the key they want; the next key press becomes the new "open settings" binding and
 * is applied to the live [net.minecraft.client.KeyMapping] immediately. Escape cancels.
 */
class KeybindCaptureScreen(
    private val configParent: Screen?,
    private val current: String,
) : Screen(Component.translatable("dsd.keybind.title")) {

    override fun keyPressed(event: KeyEvent): Boolean {
        if (event.key() == InputConstants.KEY_ESCAPE) {
            reopenConfig()
            return true
        }

        val key = InputConstants.getKey(event)
        if (key == InputConstants.UNKNOWN) return true

        DsdMod.configStore.update { it.ui.openKey = key.name }
        DsdMod.configStore.flushIfDirty()

        if (!OpenKeyBinding.apply(key.name)) {
            Dsd.logger.warn("[{}] could not apply open-ui keybind '{}'", Dsd.NAME, key.name)
            DsdMod.configStore.update { it.ui.openKey = current }
            DsdMod.configStore.flushIfDirty()
        }

        reopenConfig()
        return true
    }

    /**
     * The config screen is rebuilt instead of reused: YACL evaluates button labels when the screen is
     * constructed, so returning to the old instance would keep showing the previous binding.
     */
    private fun reopenConfig() {
        Dsd.mc.gui.setScreen(DsdConfigScreen.create(configParent, DsdMod.configStore.config))
    }

    override fun extractRenderState(
        guiGraphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        partialTick: Float,
    ) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick)

        guiGraphics.centeredText(font, title, width / 2, height / 2 - 40, 0xFFFFFFFF.toInt())
        guiGraphics.centeredText(
            font,
            Component.translatable("dsd.keybind.press"),
            width / 2,
            height / 2 - 16,
            0xFFFFD54F.toInt(),
        )
        guiGraphics.centeredText(
            font,
            Component.translatable("dsd.keybind.current", current),
            width / 2,
            height / 2 + 8,
            0xFFAAAAAA.toInt(),
        )
        guiGraphics.centeredText(
            font,
            Component.translatable("dsd.keybind.cancel"),
            width / 2,
            height / 2 + 32,
            0xFF808080.toInt(),
        )
    }

    override fun onClose() {
        reopenConfig()
    }
}
