package com.notkeke.dsd.stats

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Expected values are the reference points documented in `docs/spec/stats.md` §4.
 */
class XpTableTest {

    @Test
    fun `the first level costs 50 xp`() {
        assertEquals(LevelProgress(0, 0.0), XpTable.levelWithProgress(0))
        assertEquals(LevelProgress(0, 0.5), XpTable.levelWithProgress(25))
        assertEquals(LevelProgress(1, 1.0), XpTable.levelWithProgress(50))
    }

    @Test
    fun `cumulative reference points land exactly on their level`() {
        assertEquals(LevelProgress(25, 25.0), XpTable.levelWithProgress(668_640))
        assertEquals(LevelProgress(30, 30.0), XpTable.levelWithProgress(3_084_640))
        assertEquals(LevelProgress(40, 40.0), XpTable.levelWithProgress(51_559_640))
        assertEquals(LevelProgress(50, 50.0), XpTable.levelWithProgress(569_809_640))
    }

    @Test
    fun `xp beyond the cap costs 200 million per level`() {
        // 1,821,809,640 XP => 56.26 (spec §4).
        assertEquals(LevelProgress(56, 56.26), XpTable.levelWithProgress(1_821_809_640))
        assertEquals(LevelProgress(51, 51.5), XpTable.levelWithProgress(569_809_640 + 300_000_000))
    }

    @Test
    fun `progress is rounded to two decimals`() {
        // Level 1 needs 50, level 2 needs 75.
        assertEquals(LevelProgress(1, 1.01), XpTable.levelWithProgress(51)) // 1/75 = 0.0133…
        assertEquals(LevelProgress(1, 1.03), XpTable.levelWithProgress(52)) // 2/75 = 0.0266…
    }

    @Test
    fun `formatTime always renders XmYYs and truncates`() {
        assertEquals("1m34s", XpTable.formatTime(94_000))
        assertEquals("10m01s", XpTable.formatTime(601_000))
        assertEquals("0m59s", XpTable.formatTime(59_000))
        assertEquals("0m00s", XpTable.formatTime(0))
        assertEquals("1m39s", XpTable.formatTime(99_999))
        assertEquals("59m59s", XpTable.formatTime(3_599_999))
    }
}
