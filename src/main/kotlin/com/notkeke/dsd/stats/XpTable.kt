package com.notkeke.dsd.stats

/**
 * A Skyblock level plus the progress towards the next one.
 *
 * [withProgress] is `level + xpIntoLevel / xpNeededForNextLevel`, clamped and rounded to two
 * decimals — the value DSD printed (`56.26`, `50.0`).
 */
data class LevelProgress(val level: Int, val withProgress: Double)

/**
 * Skyblock dungeon XP curve, ported from DSD's `xp_table`.
 *
 * `XP_TABLE[n - 1]` is the XP needed to go from level `n - 1` to `n`. Past level 50 every level costs
 * a flat 200,000,000 XP.
 */
object XpTable {

    const val LEVEL_CAP: Int = 50
    const val XP_PER_LEVEL_BEYOND_CAP: Long = 200_000_000L

    /** XP needed for levels 1..50, in order. */
    val XP_TABLE: List<Long> = listOf(
        50L, 75L, 110L, 160L, 230L, 330L, 470L, 670L, 950L, 1_340L,
        1_890L, 2_665L, 3_760L, 5_260L, 7_380L, 10_300L, 14_400L, 20_000L, 27_600L, 38_000L,
        52_500L, 71_500L, 97_000L, 132_000L, 180_000L, 243_000L, 328_000L, 445_000L, 600_000L, 800_000L,
        1_065_000L, 1_410_000L, 1_900_000L, 2_500_000L, 3_300_000L, 4_300_000L, 5_600_000L, 7_200_000L, 9_200_000L, 12_000_000L,
        15_000_000L, 19_000_000L, 24_000_000L, 30_000_000L, 38_000_000L, 48_000_000L, 60_000_000L, 75_000_000L, 93_000_000L, 116_250_000L,
    )

    init {
        require(XP_TABLE.size == LEVEL_CAP) { "XP table must hold exactly $LEVEL_CAP entries" }
    }

    fun levelWithProgress(totalXp: Long): LevelProgress {
        if (totalXp <= 0L) return LevelProgress(0, 0.0)

        var remaining = totalXp
        var level = 0
        while (level < LEVEL_CAP && remaining >= XP_TABLE[level]) {
            remaining -= XP_TABLE[level]
            level++
        }

        val needed: Long = if (level < LEVEL_CAP) XP_TABLE[level] else XP_PER_LEVEL_BEYOND_CAP
        if (level >= LEVEL_CAP) {
            level += (remaining / XP_PER_LEVEL_BEYOND_CAP).toInt()
            remaining %= XP_PER_LEVEL_BEYOND_CAP
        }

        val progress = (remaining.toDouble() / needed.toDouble()).coerceIn(0.0, 1.0)
        val rounded = Math.round((level + progress) * 100.0) / 100.0
        return LevelProgress(level, rounded)
    }

    /**
     * DSD's floor-time rendering: whole seconds, truncated (never rounded), always `XmYYs`.
     */
    fun formatTime(millis: Long): String {
        val totalSeconds = (millis.coerceAtLeast(0L)) / 1_000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "${minutes}m${seconds.toString().padStart(2, '0')}s"
    }
}
