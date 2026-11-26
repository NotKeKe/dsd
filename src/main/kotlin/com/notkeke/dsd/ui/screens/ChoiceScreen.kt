package com.notkeke.dsd.ui.screens

import com.notkeke.dsd.DsdMod
import com.notkeke.dsd.ui.DsdConfigScreen
import com.notkeke.dsd.ui.EnumOptionSpec
import com.notkeke.dsd.ui.SettingsModel
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Value picker for one enum setting: a row per allowed value, the current one marked.
 *
 * YACL's `DropdownStringController` renders its popup wrongly on 26.2 (transparent, text drawn over
 * other rows), so enum settings open this page instead of a dropdown. Picking a value writes it into
 * the live config, saves, and rebuilds the settings screen; `Esc` returns without changing anything.
 */
class ChoiceScreen(
    parent: Screen?,
    private val spec: EnumOptionSpec,
    private val configParent: Screen?,
) : ListScreen(parent, Component.translatable(spec.labelKey)) {

    override fun init() {
        building = true
        val left = contentLeft()
        val buttonWidth = contentWidth()
        var y = rowsTop()

        spec.values.forEach { value ->
            val current = spec.getter() == value
            addRenderableWidget(
                Button.builder(rowLabel(value, current)) { pick(value) }
                    .bounds(left, y, buttonWidth, 20)
                    .build(),
            )
            y += rowHeight
        }

        addRenderableWidget(
            Button.builder(Component.translatable("dsd.button.cancel")) { onClose() }
                .bounds(width / 2 - 60, height - 28, 120, 20)
                .build(),
        )

        building = false
    }

    /** The current value is marked with a caret so the picker doubles as a read-out. */
    private fun rowLabel(value: Enum<*>, current: Boolean): Component {
        val label = Component.translatable(SettingsModel.enumLabelKey(value))
        return if (current) Component.literal("> ").append(label) else label
    }

    private fun pick(value: Enum<*>) {
        spec.setter(value)
        DsdMod.configStore.markDirty()
        DsdMod.configStore.flushIfDirty()
        minecraft.gui.setScreen(DsdConfigScreen.create(configParent, DsdMod.configStore.config))
    }

    private fun rowsTop(): Int = 44

    override fun extractBackground(
        guiGraphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        partialTick: Float,
    ) {
        super.extractBackground(guiGraphics, mouseX, mouseY, partialTick)
        drawPanel(guiGraphics)
    }

    override fun extractRenderState(
        guiGraphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        partialTick: Float,
    ) {
        super.extractRenderState(guiGraphics, mouseX, mouseY, partialTick)
        drawTitle(guiGraphics)
        guiGraphics.text(
            font,
            Component.translatable("dsd.choice.current", Component.translatable(SettingsModel.enumLabelKey(spec.getter()))),
            contentLeft(),
            30,
            GREY,
        )
    }
}
