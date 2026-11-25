package com.notkeke.dsd.parity

import com.notkeke.dsd.stats.LevelProgress
import com.notkeke.dsd.stats.XpTable
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Golden parity tests for `docs/spec/stats.md` §4 (XP table and time formatting).
 *
 * Expected values are DSD's documented reference points, not values derived from the implementation.
 */
class XpTableParityTest {

    @Test
    fun `zero xp is level zero with no progress`() {
        assertEquals(LevelProgress(level = 0, withProgress = 0.0), XpTable.levelWithProgress(0))
    }

    @Test
    fun `cumulative reference points land exactly on their level`() {
        assertEquals(LevelProgress(level = 25, withProgress = 25.0), XpTable.levelWithProgress(668_640))
        assertEquals(LevelProgress(level = 30, withProgress = 30.0), XpTable.levelWithProgress(3_084_640))
        assertEquals(LevelProgress(level = 40, withProgress = 40.0), XpTable.levelWithProgress(51_559_640))
        assertEquals(LevelProgress(level = 50, withProgress = 50.0), XpTable.levelWithProgress(569_809_640))
    }

    @Test
    fun `the documented sample total is level 56 point 26`() {
        assertEquals(LevelProgress(level = 56, withProgress = 56.26), XpTable.levelWithProgress(1_821_809_640))
    }

    @Test
    fun `progress is the fraction into the next level, rounded to two decimals`() {
        // Level 26 costs XP_TABLE[26] = 243,000, so half of it is 25.5.
        assertEquals(LevelProgress(level = 25, withProgress = 25.5), XpTable.levelWithProgress(668_640 + 121_500))
        // Level 1 costs 50: 49 XP is 0.98 of the way to level 1.
        assertEquals(LevelProgress(level = 0, withProgress = 0.98), XpTable.levelWithProgress(49))
    }

    @Test
    fun `progress is clamped to the zero to one range`() {
        val justBelow = XpTable.levelWithProgress(668_639)
        assertEquals(24, justBelow.level)
        assertTrue(
            justBelow.withProgress - justBelow.level in 0.0..1.0,
            "progress must never escape [0, 1] (was ${justBelow.withProgress})",
        )
    }

    @Test
    fun `levels beyond the cap cost 200 million xp each`() {
        assertEquals(LevelProgress(level = 51, withProgress = 51.0), XpTable.levelWithProgress(769_809_640))
        assertEquals(LevelProgress(level = 52, withProgress = 52.0), XpTable.levelWithProgress(969_809_640))
        assertEquals(LevelProgress(level = 56, withProgress = 56.5), XpTable.levelWithProgress(1_869_809_640))
    }

    @Test
    fun `formatTime always renders XmYYs`() {
        assertEquals("1m34s", XpTable.formatTime(94_000))
        assertEquals("0m59s", XpTable.formatTime(59_000))
        assertEquals("1m00s", XpTable.formatTime(60_000))
        assertEquals("10m01s", XpTable.formatTime(601_000))
        assertEquals("59m59s", XpTable.formatTime(3_599_999))
    }

    @Test
    fun `formatTime truncates instead of rounding`() {
        // 59.999 s must stay 0m59s, never become 1m00s.
        assertEquals("0m59s", XpTable.formatTime(59_999))
        // 94.999 s is still 1m34s, not 1m35s.
        assertEquals("1m34s", XpTable.formatTime(94_999))
    }
}
