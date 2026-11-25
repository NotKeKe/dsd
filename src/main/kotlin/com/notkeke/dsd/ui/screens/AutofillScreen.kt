package com.notkeke.dsd.ui.screens

import com.notkeke.dsd.DsdMod
import com.notkeke.dsd.ui.AutofillEditResult
import com.notkeke.dsd.ui.AutofillEditorModel
import com.notkeke.dsd.ui.AutofillField
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Auto-fill rule editor: add form, rows (item, target, trigger, enabled), pause/resume and delete.
 * Validation lives in [AutofillEditorModel]; this screen renders the per-field errors inline.
 */
class AutofillScreen(parent: Screen?) : ListScreen(parent, Component.translatable("dsd.autofill.title")) {

    private val model = AutofillEditorModel(DsdMod.configStore.config.autofill)
    private var errors: Map<AutofillField, String> = emptyMap()

    override fun init() {
        building = true
        val left = contentLeft()
        val formY = 46

        val itemField = EditBox(font, left, formY, 150, 20, Component.translatable("dsd.field.item_id"))
        itemField.setHint(Component.translatable("dsd.hint.item_id"))
        itemField.setMaxLength(64)
        addRenderableWidget(itemField)

        val targetField = EditBox(font, left + 160, formY, 60, 20, Component.translatable("dsd.field.target"))
        targetField.setHint(Component.literal("1"))
        targetField.setMaxLength(4)
        addRenderableWidget(targetField)

        val triggerField = EditBox(
            font,
            left,
            formY + 24,
            contentWidth() - 10,
            20,
            Component.translatable("dsd.field.trigger"),
        )
        triggerField.setHint(Component.translatable("dsd.hint.trigger"))
        triggerField.setMaxLength(200)
        addRenderableWidget(triggerField)

        addRenderableWidget(
            Button.builder(Component.translatable("dsd.button.add")) {
                addRule(itemField, targetField, triggerField)
            }.bounds(left + 230, formY, 80, 20).build(),
        )

        val rowsTop = rowsTop()
        val visible = visibleRows(rowsTop)
        maxScroll = (model.rules.size - visible).coerceAtLeast(0)
        scrollOffset = scrollOffset.coerceIn(0, maxScroll)
        val last = minOf(model.rules.size, scrollOffset + visible)

        for (index in scrollOffset until last) {
            val rule = model.rules[index]
            val y = rowsTop + (index - scrollOffset) * rowHeight

            addRenderableWidget(
                Button.builder(
                    Component.translatable(if (rule.enabled) "dsd.button.pause" else "dsd.button.resume"),
                ) {
                    if (model.toggle(index)) {
                        DsdMod.configStore.markDirty()
                        rebuildWidgets()
                    }
                }.bounds(left + 345, y, 70, 20).build(),
            )

            addRenderableWidget(
                Button.builder(Component.translatable("dsd.button.delete")) {
                    if (model.remove(index)) {
                        DsdMod.configStore.markDirty()
                        rebuildWidgets()
                    }
                }.bounds(left + 420, y, 55, 20).build(),
            )
        }

        addRenderableWidget(
            Button.builder(Component.translatable("dsd.button.done")) { onClose() }
                .bounds(width / 2 - 60, height - 28, 120, 20)
                .build(),
        )

        building = false
    }

    private fun addRule(itemField: EditBox, targetField: EditBox, triggerField: EditBox) {
        when (val result = model.add(itemField.value, targetField.value, triggerField.value)) {
            is AutofillEditResult.Added -> {
                errors = emptyMap()
                itemField.setValue("")
                targetField.setValue("")
                triggerField.setValue("")
                DsdMod.configStore.markDirty()
                rebuildWidgets()
            }

            is AutofillEditResult.Invalid -> errors = result.errors
            is AutofillEditResult.Updated, AutofillEditResult.InvalidIndex -> Unit
        }
    }

    private fun rowsTop(): Int = 132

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
        val last = minOf(model.rules.size, scrollOffset + visibleRows(rowsTop))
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
        val rowsTop = rowsTop()
        guiGraphics.text(font, Component.translatable("dsd.list.item"), left, rowsTop - 14, GREY)
        guiGraphics.text(font, Component.translatable("dsd.list.target"), left + 115, rowsTop - 14, GREY)
        guiGraphics.text(font, Component.translatable("dsd.list.trigger"), left + 160, rowsTop - 14, GREY)

        errors.entries.forEachIndexed { index, entry ->
            guiGraphics.text(font, Component.translatable(entry.value), left, 96 + index * 10, RED)
        }

        if (model.rules.isEmpty()) {
            drawEmptyState(guiGraphics, "dsd.autofill.empty", rowsTop + 12)
        } else {
            val last = minOf(model.rules.size, scrollOffset + visibleRows(rowsTop))
            for (index in scrollOffset until last) {
                val rule = model.rules[index]
                val y = rowsTop + (index - scrollOffset) * rowHeight
                guiGraphics.text(font, Component.literal(rule.itemId), left, y + 6, WHITE)
                guiGraphics.text(font, Component.literal(rule.targetCount.toString()), left + 115, y + 6, WHITE)
                guiGraphics.text(
                    font,
                    Component.literal(font.plainSubstrByWidth(rule.trigger, 175)),
                    left + 160,
                    y + 6,
                    if (rule.enabled) GREEN else DARK_GREY,
                )
            }
        }

        guiGraphics.text(
            font,
            Component.translatable("dsd.list.count", model.rules.size),
            left,
            height - 26,
            GREY,
        )
    }
}
