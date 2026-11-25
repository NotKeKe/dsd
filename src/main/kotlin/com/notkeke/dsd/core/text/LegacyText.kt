package com.notkeke.dsd.core.text

/**
 * Parser for legacy `§`-coded strings, which is what Hypixel puts inside NBT item names and lore.
 *
 * Semantics follow vanilla (and DSD's converter):
 * * a colour code sets the colour **and clears** every style flag,
 * * style codes accumulate until the next colour code or reset,
 * * `§r` resets colour and styles,
 * * unknown codes are dropped together with their `§`.
 */
object LegacyText {

    private const val SECTION_SIGN = '\u00a7'

    private val STYLE_CODES: Map<Char, (TextStyle) -> TextStyle> = mapOf(
        'l' to { s -> s.copy(bold = true) },
        'o' to { s -> s.copy(italic = true) },
        'n' to { s -> s.copy(underlined = true) },
        'm' to { s -> s.copy(strikethrough = true) },
        'k' to { s -> s.copy(obfuscated = true) },
    )

    fun parse(raw: String): RichText {
        if (raw.isEmpty()) return RichText.EMPTY

        val spans = ArrayList<Span>()
        val buffer = StringBuilder()
        var style = TextStyle()

        fun flush() {
            if (buffer.isNotEmpty()) {
                spans += Span(buffer.toString(), style)
                buffer.clear()
            }
        }

        var index = 0
        while (index < raw.length) {
            val char = raw[index]
            if (char != SECTION_SIGN) {
                buffer.append(char)
                index++
                continue
            }

            // Lone trailing section sign: drop it.
            if (index + 1 >= raw.length) break

            val code = raw[index + 1].lowercaseChar()
            val color = TextColor.of(code)
            when {
                color != null -> {
                    flush()
                    style = TextStyle(color = color)
                }

                code == 'r' -> {
                    flush()
                    style = TextStyle()
                }

                else -> {
                    val next = STYLE_CODES[code]?.invoke(style)
                    if (next != null) {
                        flush()
                        style = next
                    }
                    // Unknown code: drop the pair, keep the current style.
                }
            }
            index += 2
        }

        flush()
        return RichText(spans)
    }
}
