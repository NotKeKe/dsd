package com.notkeke.dsd.ui.screens

import com.notkeke.dsd.DsdMod
import com.notkeke.dsd.core.config.LeapPreviewBackdrop
import com.notkeke.dsd.leap.DungeonClass
import com.notkeke.dsd.leap.DungeonPlayer
import com.notkeke.dsd.leap.LeapOverlayState
import com.notkeke.dsd.mc.McLeapCardRenderer
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Renders the four leap cards outside a dungeon so the card background, scale and title colour can be
 * compared without queuing for a Spirit Leap.
 *
 * It draws through the same [McLeapCardRenderer] the real overlay uses, with four dummy players whose
 * classes cover the colour range (gold, dark red, light purple, aqua). Nothing here can leap: clicks and
 * keys do nothing, `Esc` (or Done) returns to the settings screen.
 */
class LeapPreviewScreen(
    private val parent: Screen?,
) : Screen(Component.translatable("dsd.leap_preview.title")) {

    private val overlayState = LeapOverlayState()

    private val samplePlayers: List<DungeonPlayer> = listOf(
        DungeonPlayer("Archer", DungeonClass.ARCHER, 40, false),
        DungeonPlayer("Berserk", DungeonClass.BERSERK, 38, false),
        DungeonPlayer("Healer", DungeonClass.HEALER, 35, true),
        DungeonPlayer("Mage", DungeonClass.MAGE, 41, false),
    )

    override fun init() {
        addRenderableWidget(
            Button.builder(Component.translatable("dsd.button.done")) { onClose() }
                .bounds(width / 2 - 60, height - 28, 120, 20)
                .build(),
        )
    }

    /**
     * Draws whatever `leap.previewBackdrop` asks for, and nothing else.
     *
     * CLEAN skips the vanilla background entirely so the world stays sharp — the point of the preview is
     * to judge the cards against real surroundings, and the world is the closest thing to a dungeon
     * backdrop we have outside one.
     */
    override fun extractBackground(
        guiGraphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        partialTick: Float,
    ) {
        when (DsdMod.configStore.config.leap.previewBackdrop) {
            LeapPreviewBackdrop.CLEAN -> return
            LeapPreviewBackdrop.BLUR -> super.extractBackground(guiGraphics, mouseX, mouseY, partialTick)
            LeapPreviewBackdrop.DIM -> {
                super.extractBackground(guiGraphics, mouseX, mouseY, partialTick)
                guiGraphics.fill(0, 0, width, height, DIM_SHEET)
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

        val settings = DsdMod.configStore.config.leap
        val scale = settings.scale.coerceIn(MIN_SCALE, MAX_SCALE)
        overlayState.advance(PREVIEW_FRAME_MILLIS, mouseX.toDouble(), mouseY.toDouble(), width, height, scale)
        McLeapCardRenderer.drawAll(
            guiGraphics,
            samplePlayers,
            overlayState::hover,
            settings,
            width,
            height,
            scale,
        )

        guiGraphics.centeredText(font, title, width / 2, 8, WHITE)
        guiGraphics.centeredText(
            font,
            Component.translatable("dsd.leap_preview.backdrop", Component.translatable(enumKey(settings.cardBackground))),
            width / 2,
            20,
            GREY,
        )
        guiGraphics.centeredText(
            font,
            Component.translatable("dsd.leap_preview.screen_backdrop", Component.translatable(enumKey(settings.previewBackdrop))),
            width / 2,
            30,
            GREY,
        )
        guiGraphics.centeredText(font, Component.translatable("dsd.leap_preview.hint"), width / 2, height - 44, GREY)
    }

    private fun enumKey(value: Enum<*>): String = "dsd.enum." + value.name.lowercase()

    override fun onClose() {
        minecraft.gui.setScreen(parent)
    }

    private companion object {
        const val WHITE = 0xFFFFFFFF.toInt()
        const val GREY = 0xFFAAAAAA.toInt()

        /** The translucent black sheet behind the cards for `previewBackdrop = DIM`. */
        const val DIM_SHEET = 0xC0101010.toInt()
        const val MIN_SCALE = 0.5f
        const val MAX_SCALE = 2f

        /** One preview frame is treated as a fixed step so the hover ramp still animates. */
        const val PREVIEW_FRAME_MILLIS = 50f
    }
}
