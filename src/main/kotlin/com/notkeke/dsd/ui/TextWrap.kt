package com.notkeke.dsd.ui

/**
 * Greedy word wrap for the option explanations shown by the enum picker (`ChoiceScreen`).
 *
 * Why this seam exists instead of vanilla `Font.split(FormattedText, int)`: that helper needs a live
 * `Font` and `FormattedText`, so it cannot be unit-tested without bootstrapping the game, while these
 * descriptions are plain English sentences. Here the screen passes `font::width` as [measure], so the
 * real font metrics still drive the wrap and the decision logic stays pure and testable.
 *
 * A returned line is guaranteed to be no wider than `maxWidth` only when at least one character fits;
 * the `maxWidth <= 0` passthrough and the degenerate "not even one character fits" branch are the two
 * documented exceptions (see [wrap]).
 *
 * Hard breaking slices the string at UTF-16 code units, so it assumes plain BMP text such as the
 * shipped English descriptions; it makes no promise about surrogate pairs, CJK clusters or
 * combining marks.
 *
 * Deliberately free of `net.minecraft.*` (layering rule §2).
 */
object TextWrap {

    /**
     * Wraps [text] into lines no wider than [maxWidth] pixels according to [measure] — as long as at
     * least one character fits, since both documented exceptions below are allowed to exceed it.
     *
     * * whitespace runs collapse and no returned line starts or ends with a space;
     * * blank or whitespace-only input yields `[""]`; [maxWidth] `<= 0` returns `[text]` untouched
     *   (absent a width there is nothing sensible to break on, not even the space runs above);
     * * a word that fits alone always goes on a fresh line unsplit;
     * * a word wider than [maxWidth] by itself is hard-split into the largest prefix that fits, and its
     *   final remainder becomes the current line so the words that follow can share that line.
     *
     * Progress guarantee: when even a single UTF-16 unit is wider than [maxWidth] (a degenerate
     * [measure]), the remaining text is emitted whole as one line instead of spinning forever. That
     * is the only case where a returned line may be wider than [maxWidth].
     */
    fun wrap(text: String, maxWidth: Int, measure: (String) -> Int): List<String> {
        if (maxWidth <= 0) return listOf(text)

        val words = text.trim().split(WHITESPACE).filter { it.isNotEmpty() }
        if (words.isEmpty()) return listOf("")

        val lines = mutableListOf<String>()
        var current = ""

        fun flush() {
            if (current.isNotEmpty()) {
                lines.add(current)
                current = ""
            }
        }

        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (measure(candidate) <= maxWidth) {
                current = candidate
                continue
            }

            // The candidate does not fit. A word that fits on its own starts a fresh, unsplit line.
            if (measure(word) <= maxWidth) {
                flush()
                current = word
                continue
            }

            // The word alone is wider than the line: hard-split it at the longest fitting prefix.
            flush()
            var rest = word
            while (rest.isNotEmpty()) {
                var end = rest.length
                while (end > 0 && measure(rest.substring(0, end)) > maxWidth) end--
                if (end == 0) {
                    // Progress guarantee: not even one UTF-16 unit fits, so emit the rest as a line
                    // (possibly too wide) rather than looping forever.
                    lines.add(rest)
                    rest = ""
                } else {
                    val piece = rest.substring(0, end)
                    rest = rest.substring(end)
                    if (rest.isEmpty()) {
                        // The remainder continues like a normal word and may share the next line.
                        current = piece
                    } else {
                        lines.add(piece)
                    }
                }
            }
        }
        flush()
        return lines
    }

    private val WHITESPACE = Regex("\\s+")
}
