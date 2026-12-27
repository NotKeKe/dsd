package com.notkeke.dsd.mc

import com.notkeke.dsd.core.text.ClickAction
import com.notkeke.dsd.core.text.RichText
import com.notkeke.dsd.core.text.Span
import com.notkeke.dsd.core.text.TextColor
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.ClickEvent
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.HoverEvent
import net.minecraft.network.chat.MutableComponent
import net.minecraft.network.chat.Style

/**
 * The only place where our [RichText] becomes a Minecraft [Component].
 *
 * Everything above this adapter is plain Kotlin, which is what keeps the formatting logic unit
 * testable and a Minecraft update limited to this file.
 */
object McTextAdapter {

    fun toComponent(text: RichText): MutableComponent {
        val root = Component.empty()
        text.spans.forEach { span -> root.append(toComponent(span)) }
        return root
    }

    fun toComponent(span: Span): MutableComponent {
        val component = Component.literal(span.text)
        component.setStyle(buildStyle(span))
        return component
    }

    private fun buildStyle(span: Span): Style {
        var style = Style.EMPTY
        span.style.color?.let { color -> style = style.withColor(toFormatting(color)) }
        if (span.style.bold) style = style.withBold(true)
        if (span.style.italic) style = style.withItalic(true)
        if (span.style.underlined) style = style.withUnderlined(true)
        if (span.style.strikethrough) style = style.withStrikethrough(true)
        if (span.style.obfuscated) style = style.withObfuscated(true)
        if (span.hover.isNotEmpty()) style = style.withHoverEvent(HoverEvent.ShowText(hoverText(span.hover)))
        span.click?.let { style = style.withClickEvent(toClickEvent(it)) }
        return style
    }

    private fun toClickEvent(action: ClickAction): ClickEvent = when (action) {
        is ClickAction.RunCommand -> ClickEvent.RunCommand(action.command)
        is ClickAction.ClientAction -> ClientClickEvent(action.id)
    }

    /** DSD separated hover rows with literal newline components. */
    private fun hoverText(lines: List<RichText>): Component {
        val root = Component.empty()
        lines.forEachIndexed { index, line ->
            if (index > 0) root.append(Component.literal("\n"))
            root.append(toComponent(line))
        }
        return root
    }

    private fun toFormatting(color: TextColor): ChatFormatting =
        ChatFormatting.valueOf(color.name)
}
