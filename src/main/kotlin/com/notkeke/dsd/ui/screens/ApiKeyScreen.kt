package com.notkeke.dsd.ui.screens

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.DsdMod
import com.notkeke.dsd.core.config.DsdConfig
import com.notkeke.dsd.core.util.Mask
import com.notkeke.dsd.ui.DsdConfigScreen
import com.notkeke.dsd.ui.KeyInputResult
import com.notkeke.dsd.ui.SettingsModel
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * API key entry. The input always starts empty and the current key is shown only through
 * [Mask.apiKey] as the field placeholder, so the full key is never rendered in an editable field.
 */
class ApiKeyScreen(
    private val yaclParent: Screen?,
    private val configParent: Screen?,
    private val config: DsdConfig,
) : Screen(Component.translatable("dsd.api_key.title")) {

    private lateinit var keyField: EditBox
    private var error: Component? = null

    override fun init() {
        val left = (width - 320) / 2
        val fieldY = height / 2 - 40

        keyField = EditBox(font, left, fieldY, 320, 20, Component.translatable("dsd.option.api.key"))
        keyField.setMaxLength(128)
        keyField.setHint(Component.literal(Mask.apiKey(config.api.key)))
        addRenderableWidget(keyField)

        addRenderableWidget(
            Button.builder(Component.translatable("dsd.button.save")) { save() }
                .bounds(left, fieldY + 30, 100, 20)
                .build(),
        )
        addRenderableWidget(
            Button.builder(Component.translatable("dsd.button.clear")) { clear() }
                .bounds(left + 110, fieldY + 30, 100, 20)
                .build(),
        )
        addRenderableWidget(
            Button.builder(Component.translatable("dsd.button.cancel")) { onClose() }
                .bounds(left + 220, fieldY + 30, 100, 20)
                .build(),
        )
    }

    private fun save() {
        when (val result = SettingsModel.validateKeyInput(keyField.value)) {
            is KeyInputResult.Valid -> {
                DsdMod.configStore.update { it.api.key = result.key }
                DsdMod.configStore.flushIfDirty()
                reopenConfig()
            }

            KeyInputResult.Blank -> error = Component.translatable("dsd.error.api.key_blank")
        }
    }

    private fun clear() {
        DsdMod.configStore.update { it.api.key = "" }
        DsdMod.configStore.flushIfDirty()
        reopenConfig()
    }

    /** Rebuilds the YACL screen so its masked-key label reflects the new value. */
    private fun reopenConfig() {
        Dsd.mc.gui.setScreen(DsdConfigScreen.create(configParent, config))
    }

    override fun extractRenderState(
        guiGraphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        partialTick: Float,
    ) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick)

        guiGraphics.centeredText(font, title, width / 2, height / 2 - 100, 0xFFFFFFFF.toInt())
        guiGraphics.centeredText(
            font,
            Component.translatable("dsd.option.api.key.current", Mask.apiKey(config.api.key)),
            width / 2,
            height / 2 - 80,
            0xFFAAAAAA.toInt(),
        )
        guiGraphics.centeredText(
            font,
            Component.translatable("dsd.hint.api_key"),
            width / 2,
            height / 2 - 62,
            0xFF777777.toInt(),
        )
        error?.let {
            guiGraphics.centeredText(font, it, width / 2, height / 2 + 16, 0xFFFF5555.toInt())
        }
    }

    override fun onClose() {
        DsdMod.configStore.flushIfDirty()
        minecraft.gui.setScreen(yaclParent)
    }
}
