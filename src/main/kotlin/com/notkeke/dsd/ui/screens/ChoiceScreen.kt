package com.notkeke.dsd.ui.screens

import com.notkeke.dsd.DsdMod
import com.notkeke.dsd.ui.DsdConfigScreen
import com.notkeke.dsd.ui.EnumOptionSpec
import com.notkeke.dsd.ui.SettingsModel
import com.notkeke.dsd.ui.TextWrap
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Value picker for one enum setting: a row per allowed value, the current one marked.
 *
 * YACL's `DropdownStringController` renders its popup wrongly on 26.2 (transparent, text drawn over
 * other rows), so enum settings open this page instead of a dropdown. Picking a value writes it into
 * the live config, saves, and rebuilds the settings screen on the same tab; `Esc` returns without
 * changing anything.
 */
class ChoiceScreen(
    parent: Screen?,
    private val spec: EnumOptionSpec,
    private val configParent: Screen?,
    /** Category index of the settings tab to reopen, or `-1` to let YACL pick the first one. */
    private val restoreCategory: Int = -1,
) : ListScreen(parent, Component.translatable(spec.labelKey)) {

    /** The option's own explanation, split on `\n` into paragraphs (wrapped again at the real width). */
    private val descriptionParagraphs: List<String> =
        spec.descriptionKey
            ?.let { key -> Component.translatable(key).string.split('\n') }
            ?.filter { it.isNotBlank() }
            ?: emptyList()

    /**
     * The paragraphs above wrapped to the panel width by [TextWrap] in [init].
     *
     * Wrapping needs the real font metrics, so it cannot run during construction; `init()` runs on
     * every (re)size, which is also exactly when `contentWidth()` is current.
     */
    private var descriptionLines: List<String> = emptyList()

    override fun init() {
        descriptionLines = descriptionParagraphs.flatMap { paragraph ->
            TextWrap.wrap(paragraph, contentWidth(), font::width)
        }
        val left = contentLeft()
        val buttonWidth = contentWidth()
        val top = rowsTop()
        val visible = visibleRows(top)
        maxScroll = (spec.values.size - visible).coerceAtLeast(0)
        scrollOffset = scrollOffset.coerceIn(0, maxScroll)

        val last = minOf(spec.values.size, scrollOffset + visible)
        for (index in scrollOffset until last) {
            val value = spec.values[index]
            val current = spec.getter() == value
            addRenderableWidget(
                Button.builder(rowLabel(value, current)) { pick(value) }
                    .bounds(left, top + (index - scrollOffset) * rowHeight, buttonWidth, 20)
                    .build(),
            )
        }

        addRenderableWidget(
            Button.builder(Component.translatable("dsd.button.cancel")) { onClose() }
                .bounds(width / 2 - 60, height - 28, 120, 20)
                .build(),
        )
    }

    /** The current value is marked so the picker doubles as a read-out. */
    private fun rowLabel(value: Enum<*>, current: Boolean): Component {
        val label = Component.translatable(SettingsModel.enumLabelKey(value))
        return if (current) Component.literal("> ").append(label) else label
    }

    private fun pick(value: Enum<*>) {
        if (!SettingsModel.applyEnumChoice(spec, value)) return
        DsdMod.configStore.markDirty()
        DsdMod.configStore.flushIfDirty()
        val rebuilt = DsdConfigScreen.create(configParent, DsdMod.configStore.config)
        minecraft.gui.setScreen(rebuilt)
        // The settings screen is initialised by setScreen, so the tab can be selected right after.
        DsdConfigScreen.selectCategory(rebuilt, restoreCategory)
    }

    private fun rowsTop(): Int = 34 + descriptionLines.size * 10 + 8

    private fun visibleRows(top: Int): Int = ((height - top - 40) / rowHeight).coerceAtLeast(1)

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

        val left = contentLeft()
        guiGraphics.text(
            font,
            Component.translatable(
                "dsd.choice.current",
                Component.translatable(SettingsModel.enumLabelKey(spec.getter())),
            ),
            left,
            24,
            GREY,
        )
        descriptionLines.forEachIndexed { index, line ->
            guiGraphics.text(font, Component.literal(line), left, 34 + index * 10, DARK_GREY)
        }
    }
}
