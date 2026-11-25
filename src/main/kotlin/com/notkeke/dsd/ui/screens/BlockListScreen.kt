package com.notkeke.dsd.ui.screens

import com.notkeke.dsd.DsdMod
import com.notkeke.dsd.ui.BlockEditResult
import com.notkeke.dsd.ui.BlockListEditorModel
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Block-list editor: rows (name, reason, added), add-by-name form, per-row reason editing and removal.
 * Validation lives in [BlockListEditorModel]; this screen only renders it and reports errors inline.
 */
class BlockListScreen(parent: Screen?) : ListScreen(parent, Component.translatable("dsd.block_list.title")) {

    private val model = BlockListEditorModel(DsdMod.configStore.config.block)
    private var errorText: Component? = null

    override fun init() {
        building = true
        val left = contentLeft()
        val formY = 46

        val nameField = EditBox(font, left, formY, 200, 20, Component.translatable("dsd.field.player_name"))
        nameField.setHint(Component.translatable("dsd.hint.player_name"))
        nameField.setMaxLength(16)
        addRenderableWidget(nameField)

        addRenderableWidget(
            Button.builder(Component.translatable("dsd.button.add")) { addEntry(nameField.value) }
                .bounds(left + 210, formY, 80, 20)
                .build(),
        )

        val rowsTop = rowsTop()
        val visible = visibleRows(rowsTop)
        maxScroll = (model.entries.size - visible).coerceAtLeast(0)
        scrollOffset = scrollOffset.coerceIn(0, maxScroll)
        val last = minOf(model.entries.size, scrollOffset + visible)

        for (index in scrollOffset until last) {
            val entry = model.entries[index]
            val y = rowsTop + (index - scrollOffset) * rowHeight

            val reason = EditBox(font, left + 100, y, 170, 20, Component.translatable("dsd.field.reason"))
            reason.setMaxLength(120)
            reason.setValue(entry.reason)
            reason.setResponder { value ->
                if (!building) {
                    model.updateReason(index, value)
                    DsdMod.configStore.markDirty()
                }
            }
            addRenderableWidget(reason)

            addRenderableWidget(
                Button.builder(Component.translatable("dsd.button.remove")) {
                    if (model.remove(index)) {
                        DsdMod.configStore.markDirty()
                        rebuildWidgets()
                    }
                }.bounds(left + 360, y, 70, 20).build(),
            )
        }

        addRenderableWidget(
            Button.builder(Component.translatable("dsd.button.done")) { onClose() }
                .bounds(width / 2 - 60, height - 28, 120, 20)
                .build(),
        )

        building = false
    }

    private fun addEntry(name: String) {
        when (val result = model.add(name, "")) {
            is BlockEditResult.Added -> {
                errorText = null
                DsdMod.configStore.markDirty()
                rebuildWidgets()
            }

            BlockEditResult.InvalidName ->
                errorText = Component.translatable("dsd.error.block.name_invalid")

            BlockEditResult.Duplicate ->
                errorText = Component.translatable("dsd.error.block.duplicate")
        }
    }

    private fun rowsTop(): Int = 96

    private fun visibleRows(rowsTop: Int): Int =
        ((height - rowsTop - 40) / rowHeight).coerceAtLeast(1)

    override fun extractBackground(
        guiGraphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        partialTick: Float,
    ) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick)
        drawPanel(guiGraphics)

        val rowsTop = rowsTop()
        val last = minOf(model.entries.size, scrollOffset + visibleRows(rowsTop))
        for (index in scrollOffset until last) {
            val y = rowsTop + (index - scrollOffset) * rowHeight
            guiGraphics.fill(contentLeft() - 4, y - 2, contentRight() + 4, y + rowHeight - 4, 0x33000000)
        }
    }

    override fun extractRenderState(
        guiGraphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        partialTick: Float,
    ) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick)
        drawTitle(guiGraphics)

        val left = contentLeft()
        guiGraphics.text(font, Component.translatable("dsd.list.name"), left, 32, GREY)
        guiGraphics.text(font, Component.translatable("dsd.list.reason"), left + 100, 32, GREY)
        guiGraphics.text(font, Component.translatable("dsd.list.added"), left + 280, 32, GREY)

        val rowsTop = rowsTop()
        if (model.entries.isEmpty()) {
            drawEmptyState(guiGraphics, "dsd.block_list.empty", rowsTop + 12)
        } else {
            val last = minOf(model.entries.size, scrollOffset + visibleRows(rowsTop))
            for (index in scrollOffset until last) {
                val entry = model.entries[index]
                val y = rowsTop + (index - scrollOffset) * rowHeight
                guiGraphics.text(font, Component.literal(entry.name), left, y + 6, WHITE)
                guiGraphics.text(font, Component.literal(entry.addedAt.take(10)), left + 280, y + 6, GREY)
            }
        }

        errorText?.let { guiGraphics.text(font, it, left, 72, RED) }
        guiGraphics.text(
            font,
            Component.translatable("dsd.list.count", model.entries.size),
            left,
            height - 26,
            GREY,
        )
    }
}
