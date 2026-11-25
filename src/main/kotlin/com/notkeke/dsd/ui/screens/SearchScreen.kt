package com.notkeke.dsd.ui.screens

import com.notkeke.dsd.ui.DsdRootScreen
import com.notkeke.dsd.ui.SearchRequest
import com.notkeke.dsd.ui.SettingsModel
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Manual stats search. The name is validated by [SettingsModel.searchRequest]; the actual lookup is
 * delegated to [DsdRootScreen.statsSearch], which the lead wires to the stats feature. Until then the
 * panel honestly reports that it is not connected instead of silently doing nothing.
 */
class SearchScreen(private val parentScreen: Screen?) :
    Screen(Component.translatable("dsd.search.title")) {

    private lateinit var nameField: EditBox
    private var status: Component? = null
    private var error: Component? = null

    override fun init() {
        val left = (width - 260) / 2
        val fieldY = height / 2 - 30

        nameField = EditBox(font, left, fieldY, 180, 20, Component.translatable("dsd.field.player_name"))
        nameField.setHint(Component.translatable("dsd.hint.player_name"))
        nameField.setMaxLength(16)
        addRenderableWidget(nameField)

        addRenderableWidget(
            Button.builder(Component.translatable("dsd.button.search")) { submit() }
                .bounds(left + 190, fieldY, 70, 20)
                .build(),
        )
        addRenderableWidget(
            Button.builder(Component.translatable("dsd.button.cancel")) { onClose() }
                .bounds(left + 60, fieldY + 40, 140, 20)
                .build(),
        )
    }

    private fun submit() {
        when (val request = SettingsModel.searchRequest(nameField.value)) {
            is SearchRequest.Valid -> {
                val search = DsdRootScreen.statsSearch
                if (search == null) {
                    error = null
                    status = Component.translatable("dsd.status.not_connected")
                } else {
                    error = null
                    status = Component.translatable("dsd.search.searching", request.name)
                    search(request.name)
                }
            }

            is SearchRequest.Invalid -> {
                status = null
                error = Component.translatable(request.errorKey)
            }
        }
    }

    override fun extractRenderState(
        guiGraphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        partialTick: Float,
    ) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick)

        guiGraphics.centeredText(font, title, width / 2, height / 2 - 90, 0xFFFFFFFF.toInt())
        guiGraphics.centeredText(
            font,
            Component.translatable("dsd.search.prompt"),
            width / 2,
            height / 2 - 50,
            0xFFAAAAAA.toInt(),
        )

        status?.let {
            guiGraphics.centeredText(font, it, width / 2, height / 2 + 40, 0xFFFFFF55.toInt())
        }
        error?.let {
            guiGraphics.centeredText(font, it, width / 2, height / 2 + 40, 0xFFFF5555.toInt())
        }
    }

    override fun onClose() {
        minecraft.gui.setScreen(parentScreen)
    }
}
