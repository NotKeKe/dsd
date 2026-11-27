package com.notkeke.dsd.parity

import com.notkeke.dsd.core.text.RichText
import com.notkeke.dsd.core.text.Span
import com.notkeke.dsd.core.text.TextColor
import com.notkeke.dsd.stats.ArmorSlot
import com.notkeke.dsd.stats.DungeonClass
import com.notkeke.dsd.stats.FloorRecord
import com.notkeke.dsd.stats.ItemCounts
import com.notkeke.dsd.stats.LevelProgress
import com.notkeke.dsd.stats.OwnedEntry
import com.notkeke.dsd.stats.PlayerDungeonStats
import com.notkeke.dsd.stats.StatsFormatter
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Golden parity tests for the 8-line DSD stats block (`docs/spec/stats.md` §5–§7).
 *
 * Expected strings are literal DSD output from the spec; colours are the documented `§` codes.
 */
class StatsFormatterParityTest {

    private val fullClasses = mapOf(
        DungeonClass.ARCHER to LevelProgress(56, 56.26),
        DungeonClass.BERSERK to LevelProgress(25, 25.5),
        DungeonClass.HEALER to LevelProgress(30, 30.25),
        DungeonClass.MAGE to LevelProgress(40, 40.5),
        DungeonClass.TANK to LevelProgress(50, 50.5),
    )

    private fun stats(
        name: String = "ParityTester",
        catacombs: LevelProgress = LevelProgress(50, 50.5),
        secrets: Long = 1_234,
        totalRuns: Long = 109,
        classes: Map<DungeonClass, LevelProgress> = fullClasses,
        magicalPower: Long = 1_234,
        normalFloors: List<FloorRecord> = List(8) { FloorRecord() },
        masterFloors: List<FloorRecord> = List(7) { FloorRecord() },
        armor: List<ArmorSlot> = List(4) { ArmorSlot() },
        items: ItemCounts = ItemCounts(),
        pets: List<String> = emptyList(),
    ) = PlayerDungeonStats(
        name = name,
        catacombs = catacombs,
        secrets = secrets,
        totalRuns = totalRuns,
        classes = classes,
        magicalPower = magicalPower,
        normalFloors = normalFloors,
        masterFloors = masterFloors,
        armor = armor,
        items = items,
        pets = pets,
    )

    private fun lines(stats: PlayerDungeonStats): List<String> =
        StatsFormatter.format(stats).map { it.plain }

    private fun RichText.spanWith(token: String): Span? = spans.firstOrNull { token in it.text }

    private fun RichText.exact(text: String): Span? = spans.firstOrNull { it.text == text }

    private fun RichText.colourOf(token: String): TextColor? = spanWith(token)?.style?.color

    private fun RichText.exactColour(text: String): TextColor? = exact(text)?.style?.color

    private fun hoverLines(line: RichText, token: String): List<String> =
        line.spanWith(token)?.hover?.map { it.plain } ?: emptyList()

    // ---------------------------------------------------------------- 8 lines

    @Test
    fun `the documented player renders exactly eight lines`() {
        val formatted = StatsFormatter.format(
            stats(
                armor = List(4) { ArmorSlot() },
                items = ItemCounts(owned = listOf(OwnedEntry("Terminator", 2)), missing = listOf("Claymore", "Gyro")),
            ),
        )

        assertEquals(8, formatted.size)
        assertEquals(
            listOf(
                "---------- ParityTester ----------",
                "Cata: 50.5 | Secrets: 1,234 (11.32)",
                "Classes: 56.26/25.5/30.25/40.5/50.5 (Avg: 40.2)",
                "Floors: Normal | Master | MP: 1,234",
                "Armor: ⛑ | 🛡 | 👖 | 👢",
                "Owned: ✔ 1",
                "Missing: ✖ Claymore | ✖ Gyro",
                "--------------------",
            ),
            formatted.map { it.plain },
        )
    }

    @Test
    fun `the closing rule is twenty grey dashes without a tooltip`() {
        val closing = StatsFormatter.format(stats()).last()

        assertTrue(closing.spans.isNotEmpty(), "the closing rule still needs its span")
        assertTrue(closing.spans.all { it.style.color == TextColor.GRAY }, "every dash is grey")
        assertTrue(closing.spans.all { it.hover.isEmpty() }, "the closing rule carries no tooltip")
    }

    @Test
    fun `the name line keeps the ten dash decoration in grey and the name in gold`() {
        val first = StatsFormatter.format(stats()).first()

        assertEquals(TextColor.GRAY, first.spanWith("----------")?.style?.color)
        assertEquals(TextColor.GOLD, first.spanWith("ParityTester")?.style?.color)
    }

    // ------------------------------------------------------------- catacombs

    @Test
    fun `catacomb colour follows the documented bands`() {
        fun cataColour(level: LevelProgress, rendered: String): TextColor? =
            StatsFormatter.format(stats(catacombs = level))[1].colourOf(rendered)

        assertEquals(TextColor.GREEN, cataColour(LevelProgress(24, 24.9), "24.9"), "under 25 is green")
        assertEquals(TextColor.YELLOW, cataColour(LevelProgress(25, 25.0), "25.0"), "25 is yellow")
        assertEquals(TextColor.YELLOW, cataColour(LevelProgress(39, 39.9), "39.9"), "under 40 is yellow")
        assertEquals(TextColor.GOLD, cataColour(LevelProgress(40, 40.0), "40.0"), "40 is gold (DSD orange fix)")
        assertEquals(TextColor.GOLD, cataColour(LevelProgress(49, 49.9), "49.9"), "under 50 is gold")
        assertEquals(TextColor.RED, cataColour(LevelProgress(50, 50.0), "50.0"), "50 and above is red")
    }

    @Test
    fun `secrets are grouped and the average uses two decimals`() {
        val line = StatsFormatter.format(stats(secrets = 1_234, totalRuns = 109))[1]

        assertEquals(TextColor.YELLOW, line.colourOf("1,234"))
        assertEquals(TextColor.AQUA, line.colourOf("11.32"))
    }

    @Test
    fun `average secrets is zero point zero when there are no runs`() {
        val line = StatsFormatter.format(stats(secrets = 999, totalRuns = 0))[1]

        assertTrue(line.plain.endsWith(" (0.0)"), "no runs must not divide by zero: ${line.plain}")
    }

    // --------------------------------------------------------------- classes

    @Test
    fun `classes keep the documented order and colours`() {
        val line = StatsFormatter.format(stats())[2]

        assertEquals(TextColor.RED, line.colourOf("56.26"))
        assertEquals(TextColor.GOLD, line.colourOf("25.5"))
        assertEquals(TextColor.LIGHT_PURPLE, line.colourOf("30.25"))
        assertEquals(TextColor.AQUA, line.colourOf("40.5"))
        assertEquals(TextColor.GREEN, line.colourOf("50.5"))
        assertEquals(TextColor.DARK_GRAY, line.colourOf("/"))
    }

    @Test
    fun `the class average uses the integer levels with one decimal`() {
        val line = StatsFormatter.format(stats())[2]

        // (56 + 25 + 30 + 40 + 50) / 5 = 40.2, not the mean of the fractional values.
        assertEquals(TextColor.DARK_AQUA, line.colourOf("40.2"))
    }

    @Test
    fun `a player without class xp shows zero point zero for every class`() {
        val line = StatsFormatter.format(stats(classes = emptyMap()))[2]

        assertEquals("Classes: 0.0/0.0/0.0/0.0/0.0 (Avg: 0.0)", line.plain)
    }

    // ---------------------------------------------------------------- floors

    @Test
    fun `the floors line shows normal, master and magical power with documented colours`() {
        val line = StatsFormatter.format(stats(magicalPower = 1_234))[3]

        assertEquals("Floors: Normal | Master | MP: 1,234", line.plain)
        assertEquals(TextColor.WHITE, line.colourOf("Normal"))
        assertEquals(TextColor.DARK_GRAY, line.colourOf("Master"))
        assertEquals(TextColor.GRAY, line.colourOf("MP: "))
        assertEquals(TextColor.LIGHT_PURPLE, line.colourOf("1,234"))
    }

    // ----------------------------------------------------------------- armor

    @Test
    fun `filled armor slots are aqua and empty slots are grey`() {
        val filled = listOf(
            ArmorSlot("§6Ancient Golden Helmet"),
            ArmorSlot("§5Necron's Chestplate"),
            ArmorSlot(),
            ArmorSlot(),
        )
        val line = StatsFormatter.format(stats(armor = filled))[4]

        assertEquals("Armor: ⛑ | 🛡 | 👖 | 👢", line.plain)
        assertEquals(TextColor.AQUA, line.colourOf("⛑"))
        assertEquals(TextColor.AQUA, line.colourOf("🛡"))
        assertEquals(TextColor.GRAY, line.colourOf("👖"))
        assertEquals(TextColor.GRAY, line.colourOf("👢"))
    }

    // ------------------------------------------------------- owned / missing

    @Test
    fun `owned shows the distinct entry count and missing lists the rest`() {
        val formatted = StatsFormatter.format(
            stats(items = ItemCounts(owned = listOf(OwnedEntry("Terminator", 2), OwnedEntry("Claymore", 1)), missing = listOf("Gyro"))),
        )

        assertEquals("Owned: ✔ 2", formatted[5].plain)
        assertEquals(TextColor.GREEN, formatted[5].colourOf("✔"))
        assertEquals(TextColor.WHITE, formatted[5].colourOf("2"))
        assertEquals("Missing: ✖ Gyro", formatted[6].plain)
        assertEquals(TextColor.RED, formatted[6].colourOf("✖"))
        assertEquals(TextColor.WHITE, formatted[6].colourOf("Gyro"))
    }

    @Test
    fun `an all owned player shows None for missing`() {
        val labels = listOf(
            "Claymore", "Gyro", "Ice Spray", "Spring Boots", "Terminator",
            "Wither Blade", "Spirit", "EDrag", "GDrag",
        )
        val allOwned = ItemCounts(owned = labels.map { OwnedEntry(it, 1) })
        val formatted = StatsFormatter.format(stats(items = allOwned))

        assertEquals("Missing: None", formatted[6].plain)
        assertEquals(TextColor.DARK_GRAY, formatted[6].colourOf("None"))
        assertFalse(formatted[6].plain.contains("✖"))
    }

    @Test
    fun `nothing owned shows a zero count and None in the hover`() {
        val formatted = StatsFormatter.format(stats(items = ItemCounts()))

        assertEquals("Owned: ✔ 0", formatted[5].plain)
        assertEquals(listOf("None"), hoverLines(formatted[5], "✔"))
    }

    // ---------------------------------------------------------------- hovers

    @Test
    fun `the floors hover lists existing floors in ascending order with headers`() {
        val normal = List(8) { FloorRecord() }.toMutableList().also {
            it[1] = FloorRecord(s = 95_000, sPlus = 96_000, comp = 94_000)
            it[2] = FloorRecord(s = 231_000, sPlus = null, comp = 232_000)
        }
        val master = List(7) { FloorRecord() }.toMutableList().also {
            it[0] = FloorRecord(s = 318_000, sPlus = 322_000, comp = 312_000)
        }
        val line = StatsFormatter.format(stats(normalFloors = normal, masterFloors = master))[3]

        val hover = hoverLines(line, "Normal")
        assertEquals("Floor | S | S+ | COMP", hover.first())
        assertEquals(
            listOf(
                "F1: 1m35s | 1m36s | 1m34s",
                "F2: 3m51s | - | 3m52s",
                "M1: 5m18s | 5m22s | 5m12s",
            ),
            hover.drop(1),
        )
    }

    @Test
    fun `the floors hover uses the documented column colours and dashes`() {
        val normal = List(8) { FloorRecord() }.toMutableList().also {
            it[1] = FloorRecord(s = 95_000, sPlus = null, comp = 94_000)
        }
        val line = StatsFormatter.format(stats(normalFloors = normal))[3]
        val hoverLine = StatsFormatter.format(stats(normalFloors = normal))[3]
            .spanWith("Normal")!!.hover

        val header = hoverLine[0]
        assertEquals(TextColor.GRAY, header.exactColour("Floor"))
        assertEquals(TextColor.WHITE, header.exactColour("S"))
        assertEquals(TextColor.AQUA, header.exactColour("S+"))
        assertEquals(TextColor.GREEN, header.exactColour("COMP"))

        val row = hoverLine[1]
        assertEquals(TextColor.GOLD, row.colourOf("F1"))
        assertEquals(TextColor.WHITE, row.colourOf("1m35s"))
        assertEquals(TextColor.DARK_GRAY, row.colourOf("-"))
        assertEquals(TextColor.GREEN, row.colourOf("1m34s"))
        assertNotNull(line.spanWith("Normal"))
    }

    @Test
    fun `a player without floor data gets a No data hover`() {
        val line = StatsFormatter.format(stats())[3]

        val hover = line.spanWith("Normal")!!.hover
        assertEquals(listOf("No data"), hover.map { it.plain })
        assertEquals(TextColor.DARK_GRAY, hover.single().colourOf("No data"))
    }

    @Test
    fun `the armor hover shows the item name and retained lore lines`() {
        val armor = listOf(
            ArmorSlot("§6Ancient Golden Helmet", listOf("§7Defense: §a+123", "§7Mana: §a+50")),
            ArmorSlot(),
            ArmorSlot(),
            ArmorSlot(),
        )
        val line = StatsFormatter.format(stats(armor = armor))[4]

        val hover = line.spanWith("⛑")!!.hover
        assertEquals(
            listOf("Ancient Golden Helmet", "Defense: +123", "Mana: +50"),
            hover.map { it.plain },
        )
        // The §6 colour of the display name must survive as a span colour, never as literal text.
        assertEquals(TextColor.GOLD, hover[0].spanWith("Ancient Golden Helmet")?.style?.color)
        assertEquals(TextColor.GRAY, hover[1].spanWith("Defense: ")?.style?.color)
        assertEquals(TextColor.GREEN, hover[1].spanWith("+123")?.style?.color)
        assertTrue(
            hover.all { tooltip -> tooltip.spans.none { "§" in it.text } },
            "legacy codes must be converted, never rendered: ${hover.map { it.plain }}",
        )
    }

    @Test
    fun `an empty armor slot hover is None in dark grey`() {
        val line = StatsFormatter.format(stats())[4]

        val hover = line.spanWith("🛡")!!.hover
        assertEquals(listOf("None"), hover.map { it.plain })
        assertEquals(TextColor.DARK_GRAY, hover.single().colourOf("None"))
    }

    @Test
    fun `the owned hover counts duplicate copies in aqua`() {
        val items = ItemCounts(owned = listOf(OwnedEntry("Terminator", 2), OwnedEntry("Claymore", 1)), missing = listOf("Gyro"))
        val line = StatsFormatter.format(stats(items = items))[5]

        val hover = line.spanWith("✔")!!.hover
        assertEquals(listOf("✔ Terminator × 2", "✔ Claymore"), hover.map { it.plain })
        assertEquals(TextColor.AQUA, hover[0].colourOf("× 2"))
    }

    @Test
    fun `hover toggles remove the tooltips`() {
        val floorStats = stats(
            normalFloors = List(8) { FloorRecord() }.toMutableList().also {
                it[1] = FloorRecord(s = 95_000, sPlus = 96_000, comp = 94_000)
            },
            armor = listOf(ArmorSlot("§6Ancient Golden Helmet", listOf("§7Defense: §a+123")), ArmorSlot(), ArmorSlot(), ArmorSlot()),
            items = ItemCounts(owned = listOf(OwnedEntry("Claymore", 1))),
        )

        val noFloors = StatsFormatter.format(floorStats, showFloorHover = false)
        assertTrue(noFloors[3].spanWith("Normal")?.hover.isNullOrEmpty())

        val noArmor = StatsFormatter.format(floorStats, showArmorHover = false)
        assertTrue(noArmor[4].spans.all { it.hover.isEmpty() })

        val noOwned = StatsFormatter.format(floorStats, showOwnedHover = false)
        assertTrue(noOwned[5].spans.all { it.hover.isEmpty() })
    }

    private fun formatLevel(level: LevelProgress): String {
        val rendered = if (level.withProgress == 0.0) "0.0" else level.withProgress.toString()
        return rendered
    }
}
