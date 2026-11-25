package com.notkeke.dsd.ui.screens

import com.notkeke.dsd.DsdMod
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Shared plumbing for the list editor screens: a centred content column, mouse-wheel scrolling and
 * `Esc` returning to the screen that opened the editor (the YACL config screen).
 */
abstract class ListScreen(
    private val parentScreen: Screen?,
    title: Component,
) : Screen(title) {

    protected var scrollOffset: Int = 0
    protected var maxScroll: Int = 0
    protected val rowHeight: Int = 22

    /** Suppresses `EditBox` responders while widgets are being populated. */
    protected var building: Boolean = false

    protected fun scrollBy(delta: Int) {
        if (maxScroll <= 0) return
        val next = (scrollOffset + delta).coerceIn(0, maxScroll)
        if (next == scrollOffset) return
        scrollOffset = next
        rebuildWidgets()
    }

    override fun mouseScrolled(mouseX: Double, mouseY: Double, scrollX: Double, scrollY: Double): Boolean {
        if (scrollY == 0.0 || maxScroll <= 0) {
            return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY)
        }
        scrollBy(if (scrollY < 0) 1 else -1)
        return true
    }

    override fun onClose() {
        DsdMod.configStore.flushIfDirty()
        minecraft.gui.setScreen(parentScreen)
    }

    protected fun contentWidth(): Int = (width - 40).coerceIn(260, 480)

    protected fun contentLeft(): Int = (width - contentWidth()) / 2

    protected fun contentRight(): Int = contentLeft() + contentWidth()

    protected fun drawPanel(guiGraphics: GuiGraphicsExtractor) {
        guiGraphics.fill(contentLeft() - 6, 24, contentRight() + 6, height - 32, 0x66000000)
    }

    protected fun drawTitle(guiGraphics: GuiGraphicsExtractor) {
        guiGraphics.centeredText(font, title, width / 2, 8, WHITE)
    }

    protected fun drawEmptyState(guiGraphics: GuiGraphicsExtractor, messageKey: String, y: Int) {
        guiGraphics.centeredText(font, Component.translatable(messageKey), width / 2, y, GREY)
    }

    protected companion object {
        const val WHITE: Int = 0xFFFFFFFF.toInt()
        const val GREY: Int = 0xFFAAAAAA.toInt()
        const val DARK_GREY: Int = 0xFF777777.toInt()
        const val RED: Int = 0xFFFF5555.toInt()
        const val GREEN: Int = 0xFF55FF55.toInt()
    }
}
