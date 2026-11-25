package com.notkeke.dsd.stats

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class StatsModelTest {

    private fun stats(secrets: Long, totalRuns: Long) = PlayerDungeonStats(
        name = "Steve",
        catacombs = LevelProgress(25, 25.5),
        secrets = secrets,
        totalRuns = totalRuns,
    )

    @Test
    fun `average secrets is zero when there are no runs`() {
        assertEquals(0.0, stats(secrets = 1_234, totalRuns = 0).averageSecrets)
    }

    @Test
    fun `average secrets divides secrets by total runs`() {
        assertEquals(12.34, stats(secrets = 1_234, totalRuns = 100).averageSecrets)
    }

    @Test
    fun `a missing class level reads as zero`() {
        assertEquals(LevelProgress(0, 0.0), stats(secrets = 0, totalRuns = 0).classProgress(DungeonClass.TANK))
    }

    @Test
    fun `an armor slot is present exactly when it has a display name`() {
        assertFalse(ArmorSlot().isPresent)
        assertTrue(ArmorSlot(name = "Necron's Chestplate").isPresent)
    }

    @Test
    fun `distinct owned counts entries not copies`() {
        val counts = ItemCounts(
            owned = listOf(OwnedEntry("Terminator", 2), OwnedEntry("Gyro", 1)),
            missing = listOf("Claymore"),
        )
        assertEquals(2, counts.distinctOwned)
    }

    @Test
    fun `floor lists are canonical and index-labelled`() {
        val normal = FloorRecord.emptyNormal()
        assertEquals(8, normal.size)
        assertEquals("E", FloorRecord.NORMAL_LABELS[0])
        assertEquals("F7", FloorRecord.NORMAL_LABELS[7])
        assertEquals(7, FloorRecord.emptyMaster().size)
        assertEquals("M1", FloorRecord.MASTER_LABELS[0])
        assertFalse(normal.all { it.hasData })
    }
}
