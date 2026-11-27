package com.notkeke.dsd.stats

import com.notkeke.dsd.core.text.LegacyText
import com.notkeke.dsd.core.text.RichText
import com.notkeke.dsd.core.text.Span
import com.notkeke.dsd.core.text.TextColor
import com.notkeke.dsd.core.text.TextStyle
import java.util.Locale

/**
 * Renders the eight-line DSD stats block and its three tooltips.
 *
 * Colours, labels and thresholds come from `docs/spec/stats.md` §5–§6. The formatter only consumes
 * already-decoded [PlayerDungeonStats]: no Minecraft types, no base64/NBT work, no network.
 */
object StatsFormatter {

    private const val SEPARATOR = " | "
    private const val DASHES = "----------"
    private const val FOOTER = "--------------------"

    private val ARMOR_ICONS = listOf("\u26D1", "\uD83D\uDEE1", "\uD83D\uDC56", "\uD83D\uDC62")

    private val CLASS_COLORS: Map<DungeonClass, TextColor> = mapOf(
        DungeonClass.ARCHER to TextColor.RED,
        DungeonClass.BERSERK to TextColor.GOLD,
        DungeonClass.HEALER to TextColor.LIGHT_PURPLE,
        DungeonClass.MAGE to TextColor.AQUA,
        DungeonClass.TANK to TextColor.GREEN,
    )

    fun format(
        stats: PlayerDungeonStats,
        showFloorHover: Boolean = true,
        showArmorHover: Boolean = true,
        showOwnedHover: Boolean = true,
    ): List<RichText> {
        val floorHover = if (showFloorHover) floorHover(stats) else emptyList()
        return listOf(
            titleLine(stats.name),
            catacombsLine(stats),
            classesLine(stats),
            floorsLine(stats, floorHover),
            armorLine(stats.armor, showArmorHover),
            ownedLine(stats.items, showOwnedHover),
            missingLine(stats.items),
            footerLine(),
        )
    }

    private fun span(text: String, color: TextColor, hover: List<RichText> = emptyList()): Span =
        Span(text, TextStyle(color = color), hover)

    private fun line(vararg spans: Span): RichText = RichText.of(*spans)

    private fun titleLine(name: String): RichText = line(
        span("$DASHES ", TextColor.GRAY),
        span(name, TextColor.GOLD),
        span(" $DASHES", TextColor.GRAY),
    )

    /** Line 8: twenty grey dashes closing the block, with no name and no tooltip (spec §5). */
    private fun footerLine(): RichText = line(span(FOOTER, TextColor.GRAY))

    private fun catacombsLine(stats: PlayerDungeonStats): RichText = line(
        span("Cata: ", TextColor.GRAY),
        span(levelText(stats.catacombs.withProgress), catacombsColor(stats.catacombs.level)),
        span(SEPARATOR, TextColor.DARK_GRAY),
        span("Secrets: ", TextColor.GRAY),
        span(grouped(stats.secrets), TextColor.YELLOW),
        span(" (", TextColor.GRAY),
        span(levelText(stats.averageSecrets), TextColor.AQUA),
        span(")", TextColor.GRAY),
    )

    private fun catacombsColor(level: Int): TextColor = when {
        level < 25 -> TextColor.GREEN
        level < 40 -> TextColor.YELLOW
        level < 50 -> TextColor.GOLD
        else -> TextColor.RED
    }

    private fun classesLine(stats: PlayerDungeonStats): RichText {
        val spans = ArrayList<Span>()
        spans += span("Classes: ", TextColor.GRAY)
        DungeonClass.entries.forEachIndexed { index, dungeonClass ->
            if (index > 0) spans += span("/", TextColor.DARK_GRAY)
            val progress = stats.classProgress(dungeonClass)
            spans += span(levelText(progress.withProgress), CLASS_COLORS.getValue(dungeonClass))
        }
        val average = DungeonClass.entries.sumOf { stats.classProgress(it).level } /
            DungeonClass.entries.size.toDouble()
        spans += span(" (", TextColor.GRAY)
        spans += span("Avg: ${String.format(Locale.ROOT, "%.1f", average)}", TextColor.DARK_AQUA)
        spans += span(")", TextColor.GRAY)
        return RichText(spans)
    }

    private fun floorsLine(stats: PlayerDungeonStats, hover: List<RichText>): RichText = line(
        span("Floors: ", TextColor.GRAY),
        span("Normal", TextColor.WHITE, hover),
        span(SEPARATOR, TextColor.DARK_GRAY),
        span("Master", TextColor.DARK_GRAY, hover),
        span(SEPARATOR, TextColor.DARK_GRAY),
        span("MP: ", TextColor.GRAY),
        span(grouped(stats.magicalPower), TextColor.LIGHT_PURPLE),
    )

    private fun armorLine(armor: List<ArmorSlot>, showHover: Boolean): RichText {
        val spans = ArrayList<Span>()
        spans += span("Armor: ", TextColor.GRAY)
        ARMOR_ICONS.forEachIndexed { index, icon ->
            if (index > 0) spans += span(SEPARATOR, TextColor.DARK_GRAY)
            val slot = armor.getOrNull(index) ?: ArmorSlot()
            val hover = if (showHover) armorSlotHover(slot) else emptyList()
            spans += span(icon, if (slot.isPresent) TextColor.AQUA else TextColor.GRAY, hover)
        }
        return RichText(spans)
    }

    private fun armorSlotHover(slot: ArmorSlot): List<RichText> {
        if (!slot.isPresent) return listOf(line(span("None", TextColor.DARK_GRAY)))
        return listOf(armorNameLine(slot.name)) + slot.lore.map(LegacyText::parse)
    }

    /**
     * Display names arrive `§`-coded (`§9Necron's Helmet`). Render the codes, but give a plain name the
     * usual gold so items without formatting still look like item names.
     */
    private fun armorNameLine(name: String): RichText {
        val parsed = LegacyText.parse(name)
        if (parsed.spans.isEmpty()) return line(span(name, TextColor.GOLD))
        return RichText(
            parsed.spans.map { span ->
                if (span.style.color == null) span.copy(style = span.style.copy(color = TextColor.GOLD)) else span
            },
        )
    }

    private fun ownedLine(items: ItemCounts, showHover: Boolean): RichText {
        val hover = if (showHover) ownedHover(items) else emptyList()
        return line(
            span("Owned: ", TextColor.GRAY),
            span("\u2714 ", TextColor.GREEN, hover),
            span(items.distinctOwned.toString(), TextColor.WHITE, hover),
        )
    }

    private fun ownedHover(items: ItemCounts): List<RichText> {
        if (items.owned.isEmpty()) return listOf(line(span("None", TextColor.DARK_GRAY)))
        return items.owned.map { entry ->
            val spans = mutableListOf(
                span("\u2714 ", TextColor.GREEN),
                span(entry.label, TextColor.WHITE),
            )
            if (entry.count > 1) spans += span(" \u00D7 ${entry.count}", TextColor.AQUA)
            RichText(spans)
        }
    }

    private fun missingLine(items: ItemCounts): RichText {
        val spans = mutableListOf(span("Missing: ", TextColor.GRAY))
        if (items.missing.isEmpty()) {
            spans += span("None", TextColor.DARK_GRAY)
            return RichText(spans)
        }
        items.missing.forEachIndexed { index, label ->
            if (index > 0) spans += span(SEPARATOR, TextColor.GRAY)
            spans += span("\u2716 ", TextColor.RED)
            spans += span(label, TextColor.WHITE)
        }
        return RichText(spans)
    }

    /** Header plus one row per floor that has data, normal floors first (ascending), then master. */
    private fun floorHover(stats: PlayerDungeonStats): List<RichText> {
        val rows = ArrayList<RichText>()
        stats.normalFloors.forEachIndexed { index, record ->
            if (record.hasData) {
                rows += floorRow(FloorRecord.NORMAL_LABELS[index], record)
            }
        }
        stats.masterFloors.forEachIndexed { index, record ->
            if (record.hasData) {
                rows += floorRow(FloorRecord.MASTER_LABELS[index], record)
            }
        }
        if (rows.isEmpty()) return listOf(line(span("No data", TextColor.DARK_GRAY)))
        val header = line(
            span("Floor", TextColor.GRAY),
            span(SEPARATOR, TextColor.DARK_GRAY),
            span("S", TextColor.WHITE),
            span(SEPARATOR, TextColor.DARK_GRAY),
            span("S+", TextColor.AQUA),
            span(SEPARATOR, TextColor.DARK_GRAY),
            span("COMP", TextColor.GREEN),
        )
        return listOf(header) + rows
    }

    private fun floorRow(label: String, record: FloorRecord): RichText = line(
        span(label, TextColor.GOLD),
        span(": ", TextColor.DARK_GRAY),
        timeSpan(record.s, TextColor.WHITE),
        span(SEPARATOR, TextColor.DARK_GRAY),
        timeSpan(record.sPlus, TextColor.AQUA),
        span(SEPARATOR, TextColor.DARK_GRAY),
        timeSpan(record.comp, TextColor.GREEN),
    )

    private fun timeSpan(millis: Long?, color: TextColor): Span =
        if (millis == null) span("-", TextColor.DARK_GRAY) else span(XpTable.formatTime(millis), color)

    /**
     * Two decimals with trailing zeros removed, but at least one decimal kept: `56.26`, `27.7`,
     * `49.0`, `0.0`.
     */
    internal fun levelText(value: Double): String {
        val rounded = Math.round(value * 100.0) / 100.0
        var text = String.format(Locale.ROOT, "%.2f", rounded)
        text = text.trimEnd('0')
        if (text.endsWith('.')) text += "0"
        return text
    }

    /** Thousands grouping with commas (`569,809,640`). */
    internal fun grouped(value: Long): String {
        val digits = value.toString()
        val negative = digits.startsWith("-")
        val body = if (negative) digits.substring(1) else digits
        val builder = StringBuilder()
        body.forEachIndexed { index, char ->
            if (index > 0 && (body.length - index) % 3 == 0) builder.append(',')
            builder.append(char)
        }
        return if (negative) "-$builder" else builder.toString()
    }
}
