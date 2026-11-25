package com.notkeke.dsd.stats

/**
 * Keeps only the armour lore lines DSD showed in the tooltip: the stat lines and the enchantment line.
 *
 * Ported verbatim from DSD's two regular expressions (see `docs/spec/stats.md` §6):
 *
 * ```python
 * _ARMOR_STAT_LINE_RE = r"^§7[A-Za-z][A-Za-z ']*: §[0-9a-f](?:\[|[+-]?\d)"
 * _ENCHANT_PART_RE    = r"^[A-Z][A-Za-z'\- ]+ [IVX]{1,4}$"
 * ```
 */
object ArmorLoreFilter {

    /** `§7Defense: §a+123`, `§7Critical Chance: §9+10%`, … */
    private val STAT_LINE = Regex("^§7[A-Za-z][A-Za-z ']*: §[0-9a-f](?:\\[|[+-]?\\d)")

    private val ENCHANT_PART = Regex("^[A-Z][A-Za-z'\\- ]+ [IVX]{1,4}$")

    private val FORMATTING = Regex("§.")

    private const val ENCHANT_SEPARATOR = ", "

    private const val COLON = ": "

    fun keep(line: String): Boolean = isStatLine(line) || isEnchantLine(line)

    private fun isStatLine(line: String): Boolean = STAT_LINE.containsMatchIn(line)

    /**
     * DSD treats a line as an enchantment list when it has no `": "` (that would make it a stat or
     * ability line) and every `", "`-separated part, formatting stripped, looks like `Name ROMAN`.
     */
    private fun isEnchantLine(line: String): Boolean {
        if (line.contains(COLON)) return false
        val stripped = FORMATTING.replace(line, "")
        if (stripped.isBlank()) return false
        return stripped.split(ENCHANT_SEPARATOR).all { ENCHANT_PART.matches(it) }
    }
}
