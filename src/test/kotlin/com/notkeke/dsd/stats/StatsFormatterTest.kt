package com.notkeke.dsd.stats

import com.notkeke.dsd.core.text.RichText
import com.notkeke.dsd.core.text.TextColor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The eight output lines and the three tooltips follow `docs/spec/stats.md` §5–§6 exactly.
 */
class StatsFormatterTest {

    private fun sampleStats() = PlayerDungeonStats(
        name = "Steve",
        catacombs = LevelProgress(50, 50.0),
        secrets = 1_234,
        totalRuns = 100,
        classes = mapOf(
            DungeonClass.ARCHER to LevelProgress(40, 40.5),
            DungeonClass.BERSERK to LevelProgress(27, 27.7),
            DungeonClass.HEALER to LevelProgress(0, 0.0),
            DungeonClass.MAGE to LevelProgress(49, 49.0),
            DungeonClass.TANK to LevelProgress(50, 50.0),
        ),
        magicalPower = 1_234,
        normalFloors = FloorRecord.emptyNormal().toMutableList().also {
            it[0] = FloorRecord(s = 94_000, sPlus = 95_000, comp = 95_000) // Entrance
            it[1] = FloorRecord(s = 94_000, sPlus = null, comp = 95_000) // F1, no S+
        },
        masterFloors = FloorRecord.emptyMaster().toMutableList().also {
            it[0] = FloorRecord(s = 120_000) // M1
        },
        armor = listOf(
            ArmorSlot("Helmet", listOf("\u00a77Defense: \u00a7a+123")),
            ArmorSlot(),
            ArmorSlot("Leggings"),
            ArmorSlot("Boots"),
        ),
        items = ItemCounts(
            owned = listOf(OwnedEntry("Terminator", 2)),
            missing = listOf("Claymore", "Gyro"),
        ),
    )

    private fun colour(text: RichText, value: String): TextColor? =
        text.spans.first { it.text == value }.style.color

    private fun hover(text: RichText, value: String): List<RichText> =
        text.spans.first { it.text == value }.hover

    /** Every span in the lines and in their tooltips, flattened. */
    private fun allSpanTexts(lines: List<RichText>): List<String> {
        val texts = mutableListOf<String>()
        fun visit(text: RichText) {
            text.spans.forEach { span ->
                texts += span.text
                span.hover.forEach(::visit)
            }
        }
        lines.forEach(::visit)
        return texts
    }

    @Test
    fun `the display is exactly eight lines in DSD layout`() {
        val lines = StatsFormatter.format(sampleStats())
        assertEquals(8, lines.size)
        assertEquals(
            listOf(
                "---------- Steve ----------",
                "Cata: 50.0 | Secrets: 1,234 (12.34)",
                "Classes: 40.5/27.7/0.0/49.0/50.0 (Avg: 33.2)",
                "Floors: Normal | Master | MP: 1,234",
                "Armor: ⛑ | 🛡 | 👖 | 👢",
                "Owned: ✔ 1",
                "Missing: ✖ Claymore | ✖ Gyro",
                "--------------------",
            ),
            lines.map { it.plain },
        )
    }

    @Test
    fun `line eight closes the block with twenty grey dashes and no hover`() {
        val closing = StatsFormatter.format(sampleStats()).last()

        assertEquals("--------------------", closing.plain)
        assertTrue(closing.spans.isNotEmpty(), "the closing rule still needs its span")
        assertTrue(closing.spans.all { it.style.color == TextColor.GRAY }, "every dash is grey")
        assertTrue(closing.spans.all { it.hover.isEmpty() }, "the closing rule carries no tooltip")
    }

    @Test
    fun `line one colours ten grey dashes around a gold name`() {
        val line = StatsFormatter.format(sampleStats())[0]
        assertEquals(TextColor.GRAY, colour(line, "---------- "))
        assertEquals(TextColor.GOLD, colour(line, "Steve"))
        assertEquals(TextColor.GRAY, colour(line, " ----------"))
    }

    @Test
    fun `catacombs colour follows the documented thresholds`() {
        fun cataColour(level: Int) = colour(
            StatsFormatter.format(sampleStats().copy(catacombs = LevelProgress(level, level.toDouble())))[1],
            level.toString() + ".0",
        )

        assertEquals(TextColor.GREEN, cataColour(24))
        assertEquals(TextColor.YELLOW, cataColour(25))
        assertEquals(TextColor.YELLOW, cataColour(39))
        assertEquals(TextColor.GOLD, cataColour(40))
        assertEquals(TextColor.GOLD, cataColour(49))
        assertEquals(TextColor.RED, cataColour(50))
    }

    @Test
    fun `secrets and average secrets use the documented colours`() {
        val line = StatsFormatter.format(sampleStats())[1]
        assertEquals(TextColor.GRAY, colour(line, "Secrets: "))
        assertEquals(TextColor.YELLOW, colour(line, "1,234"))
        assertEquals(TextColor.AQUA, colour(line, "12.34"))
        assertEquals(TextColor.DARK_GRAY, colour(line, " | "))
    }

    @Test
    fun `average secrets is zero without runs`() {
        val line = StatsFormatter.format(sampleStats().copy(totalRuns = 0))[1]
        assertEquals("Cata: 50.0 | Secrets: 1,234 (0.0)", line.plain)
    }

    @Test
    fun `class values are coloured in archer to tank order`() {
        val line = StatsFormatter.format(sampleStats())[2]
        assertEquals(TextColor.RED, colour(line, "40.5"))
        assertEquals(TextColor.GOLD, colour(line, "27.7"))
        assertEquals(TextColor.LIGHT_PURPLE, colour(line, "0.0"))
        assertEquals(TextColor.AQUA, colour(line, "49.0"))
        assertEquals(TextColor.GREEN, colour(line, "50.0"))
        assertEquals(TextColor.DARK_GRAY, colour(line, "/"))
        assertEquals(TextColor.DARK_AQUA, colour(line, "Avg: 33.2"))
    }

    @Test
    fun `missing classes read as zero progress`() {
        val line = StatsFormatter.format(sampleStats().copy(classes = emptyMap()))[2]
        assertEquals("Classes: 0.0/0.0/0.0/0.0/0.0 (Avg: 0.0)", line.plain)
        assertEquals(TextColor.RED, colour(line, "0.0"))
    }

    @Test
    fun `floor line colours and magical power grouping match the spec`() {
        val lines = StatsFormatter.format(sampleStats().copy(magicalPower = 569_809_640))
        assertEquals("Floors: Normal | Master | MP: 569,809,640", lines[3].plain)
        assertEquals(TextColor.WHITE, colour(lines[3], "Normal"))
        assertEquals(TextColor.DARK_GRAY, colour(lines[3], "Master"))
        assertEquals(TextColor.LIGHT_PURPLE, colour(lines[3], "569,809,640"))
    }

    @Test
    fun `armour icons are aqua when filled and gray when empty`() {
        val line = StatsFormatter.format(sampleStats())[4]
        assertEquals("Armor: ⛑ | 🛡 | 👖 | 👢", line.plain)
        assertEquals(TextColor.AQUA, colour(line, "⛑"))
        assertEquals(TextColor.GRAY, colour(line, "🛡"))
        assertEquals(TextColor.AQUA, colour(line, "👖"))
        assertEquals(TextColor.AQUA, colour(line, "👢"))
    }

    @Test
    fun `missing armour data still renders four empty icons`() {
        val line = StatsFormatter.format(sampleStats().copy(armor = emptyList()))[4]
        assertEquals("Armor: ⛑ | 🛡 | 👖 | 👢", line.plain)
        listOf("⛑", "🛡", "👖", "👢").forEach { assertEquals(TextColor.GRAY, colour(line, it)) }
    }

    @Test
    fun `owned line hovers every owned entry and counts copies`() {
        val line = StatsFormatter.format(sampleStats())[5]
        assertEquals("Owned: ✔ 1", line.plain)
        assertEquals(TextColor.GREEN, colour(line, "✔ "))
        assertEquals(TextColor.WHITE, colour(line, "1"))
        val hover = hover(line, "✔ ")
        assertEquals(listOf("✔ Terminator × 2"), hover.map { it.plain })
        assertEquals(TextColor.AQUA, colour(hover[0], " × 2"))
        assertTrue(hover(line, "1").isNotEmpty())
    }

    @Test
    fun `owned hover shows None when nothing is owned`() {
        val line = StatsFormatter.format(sampleStats().copy(items = ItemCounts(missing = listOf("Claymore"))))[5]
        assertEquals("Owned: ✔ 0", line.plain)
        val hover = hover(line, "✔ ")
        assertEquals(listOf("None"), hover.map { it.plain })
        assertEquals(TextColor.DARK_GRAY, hover[0].spans.single().style.color)
    }

    @Test
    fun `missing line lists every missing entry in order`() {
        val line = StatsFormatter.format(sampleStats())[6]
        assertEquals(TextColor.RED, colour(line, "✖ "))
        assertEquals(TextColor.WHITE, colour(line, "Claymore"))
        assertEquals(TextColor.GRAY, colour(line, " | "))
    }

    @Test
    fun `missing line says None in dark gray when everything is owned`() {
        val line = StatsFormatter.format(
            sampleStats().copy(items = ItemCounts(owned = listOf(OwnedEntry("Claymore", 1)))),
        )[6]
        assertEquals("Missing: None", line.plain)
        assertEquals(TextColor.DARK_GRAY, colour(line, "None"))
    }

    @Test
    fun `floor hover lists the header and only floors with data`() {
        val lines = StatsFormatter.format(sampleStats())
        val hover = hover(lines[3], "Normal")
        assertEquals(
            listOf(
                "Floor | S | S+ | COMP",
                "E: 1m34s | 1m35s | 1m35s",
                "F1: 1m34s | - | 1m35s",
                "M1: 2m00s | - | -",
            ),
            hover.map { it.plain },
        )
        assertEquals(TextColor.GRAY, colour(hover[0], "Floor"))
        assertEquals(TextColor.WHITE, colour(hover[0], "S"))
        assertEquals(TextColor.AQUA, colour(hover[0], "S+"))
        assertEquals(TextColor.GREEN, colour(hover[0], "COMP"))
        assertEquals(TextColor.GOLD, colour(hover[1], "E"))
        assertEquals(TextColor.DARK_GRAY, colour(hover[1], ": "))
        assertEquals(TextColor.WHITE, colour(hover[1], "1m34s"))
        assertEquals(TextColor.AQUA, colour(hover[1], "1m35s"))
        assertEquals(TextColor.DARK_GRAY, colour(hover[2], "-"))
        assertEquals(TextColor.GREEN, colour(hover[2], "1m35s"))
    }

    @Test
    fun `the same floor table hangs off the master token`() {
        val lines = StatsFormatter.format(sampleStats())
        assertEquals(hover(lines[3], "Normal").map { it.plain }, hover(lines[3], "Master").map { it.plain })
    }

    @Test
    fun `floor hover without data says No data`() {
        val stats = sampleStats().copy(normalFloors = emptyList(), masterFloors = emptyList())
        val hover = hover(StatsFormatter.format(stats)[3], "Normal")
        assertEquals(listOf("No data"), hover.map { it.plain })
        assertEquals(TextColor.DARK_GRAY, hover[0].spans.single().style.color)
    }

    @Test
    fun `armour hover shows the name and the retained lore per slot`() {
        val line = StatsFormatter.format(sampleStats())[4]
        val helmet = hover(line, "⛑")
        assertEquals(listOf("Helmet", "Defense: +123"), helmet.map { it.plain })
        assertEquals(TextColor.GOLD, colour(helmet[0], "Helmet"))
        assertEquals(2, helmet[1].spans.size)
        assertEquals(TextColor.GRAY, helmet[1].spans[0].style.color)
        assertEquals(TextColor.GREEN, helmet[1].spans[1].style.color)

        val empty = hover(line, "🛡")
        assertEquals(listOf("None"), empty.map { it.plain })
        assertEquals(TextColor.DARK_GRAY, empty[0].spans.single().style.color)
    }

    @Test
    fun `armour names with legacy codes are rendered instead of printed`() {
        val stats = sampleStats().copy(
            armor = listOf(ArmorSlot("\u00a79Necron's Helmet"), ArmorSlot(), ArmorSlot(), ArmorSlot()),
        )
        val helmet = hover(StatsFormatter.format(stats)[4], "⛑")

        assertEquals(listOf("Necron's Helmet"), helmet.map { it.plain })
        assertEquals(TextColor.BLUE, helmet[0].spans.single().style.color)
    }

    @Test
    fun `no line or tooltip ever prints a section sign`() {
        val stats = sampleStats().copy(
            armor = listOf(
                ArmorSlot(
                    "\u00a76Ancient Golden Helmet",
                    listOf("\u00a77Defense: \u00a7a+123", "\u00a7dLegion V, \u00a79Growth VI"),
                ),
                ArmorSlot(),
                ArmorSlot(),
                ArmorSlot(),
            ),
        )
        val lines = StatsFormatter.format(stats)

        assertTrue(allSpanTexts(lines).none { it.contains('\u00a7') })

        val helmet = hover(lines[4], "⛑")
        assertEquals("Ancient Golden Helmet", helmet[0].plain)
        assertEquals(TextColor.GOLD, helmet[0].spans.single().style.color)
        assertEquals("Defense: +123", helmet[1].plain)
    }

    @Test
    fun `hover toggles suppress only their own tooltip`() {
        val lines = StatsFormatter.format(
            sampleStats(),
            showFloorHover = false,
            showArmorHover = false,
            showOwnedHover = false,
        )
        assertTrue(hover(lines[3], "Normal").isEmpty())
        assertTrue(hover(lines[4], "⛑").isEmpty())
        assertTrue(hover(lines[5], "✔ ").isEmpty())
    }

    @Test
    fun `a level is rendered with two decimals retaining one`() {
        val line = StatsFormatter.format(
            sampleStats().copy(catacombs = LevelProgress(56, 56.26)),
        )[1]
        assertEquals("Cata: 56.26 | Secrets: 1,234 (12.34)", line.plain)
    }
}
