package com.notkeke.dsd.core.text

/** The 16 legacy chat colours, with their `§` codes. */
enum class TextColor(val legacyCode: Char) {
    BLACK('0'),
    DARK_BLUE('1'),
    DARK_GREEN('2'),
    DARK_AQUA('3'),
    DARK_RED('4'),
    DARK_PURPLE('5'),
    GOLD('6'),
    GRAY('7'),
    DARK_GRAY('8'),
    BLUE('9'),
    GREEN('a'),
    AQUA('b'),
    RED('c'),
    LIGHT_PURPLE('d'),
    YELLOW('e'),
    WHITE('f'),
    ;

    companion object {
        private val BY_CODE: Map<Char, TextColor> = entries.associateBy { it.legacyCode }

        fun of(code: Char): TextColor? = BY_CODE[code.lowercaseChar()]
    }
}

/** Immutable text style. `null` colour means "inherit the chat default". */
data class TextStyle(
    val color: TextColor? = null,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underlined: Boolean = false,
    val strikethrough: Boolean = false,
    val obfuscated: Boolean = false,
)

/** A click action attached to a text span. */
sealed interface ClickAction {
    /** Runs the command (including its leading `/`) when the span is clicked. */
    data class RunCommand(val command: String) : ClickAction

    /** Handled locally by an mc/ screen listener; [id] is looked up when the span is clicked. */
    data class ClientAction(val id: String) : ClickAction
}

/** A run of text with one style and optional hover tooltip and click action. */
data class Span(
    val text: String,
    val style: TextStyle = TextStyle(),
    val hover: List<RichText> = emptyList(),
    val click: ClickAction? = null,
)

/**
 * Minecraft-agnostic rich text.
 *
 * Features build chat output as [RichText] and the `mc/` adapter converts it into a `Component`, so
 * formatting stays unit-testable and a Minecraft update only touches the adapter.
 */
data class RichText(val spans: List<Span> = emptyList()) {

    val plain: String
        get() = buildString { spans.forEach { span -> append(span.text) } }

    fun isEmpty(): Boolean = spans.isEmpty() || spans.all { it.text.isEmpty() }

    fun append(other: RichText): RichText = RichText(spans + other.spans)

    /** Attaches the same tooltip lines to every span (used for "whole token is hoverable"). */
    fun withHover(lines: List<RichText>): RichText =
        if (lines.isEmpty()) this else RichText(spans.map { it.copy(hover = lines) })

    companion object {
        val EMPTY: RichText = RichText()

        fun of(vararg spans: Span): RichText = RichText(spans.toList())

        fun text(value: String, color: TextColor? = null): RichText =
            RichText(listOf(Span(value, TextStyle(color = color))))

        fun concat(parts: List<RichText>): RichText = RichText(parts.flatMap { it.spans })
    }
}
