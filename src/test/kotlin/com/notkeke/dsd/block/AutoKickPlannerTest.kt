package com.notkeke.dsd.block

import com.notkeke.dsd.core.config.BlockEntry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.time.Instant

class AutoKickPlannerTest {

    private val now: Instant = Instant.parse("2026-11-26T00:00:00Z")

    private fun entry(name: String = "steve", addedAt: String = "2026-11-25T10:32:09Z", reason: String = "") =
        BlockEntry(uuid = "uuid-1", name = name, reason = reason, addedAt = addedAt)

    private fun plan(
        playerName: String = "Steve",
        localPlayerName: String? = "alex",
        entry: BlockEntry? = entry(),
        autoKick: Boolean = true,
        sendKickLine: Boolean = true,
        informReason: Boolean = true,
    ) = AutoKickPlanner.plan(
        playerName = playerName,
        localPlayerName = localPlayerName,
        entry = entry,
        autoKick = autoKick,
        sendKickLine = sendKickLine,
        informReason = informReason,
        now = now,
    )

    @Test
    fun `a blocked joiner is announced and kicked`() {
        assertEquals(
            KickPlan(
                message = """Kicking Steve, reason: "You are on the block list" (added at 2026-11-25 10:32 UTC+0000)""",
                kickCommand = "party kick Steve",
            ),
            plan(),
        )
    }

    @Test
    fun `no kick line is produced when sendKickLine is off`() {
        assertEquals(KickPlan(message = null, kickCommand = "party kick Steve"), plan(sendKickLine = false))
    }

    @Test
    fun `the local player is never kicked`() {
        assertNull(plan(playerName = "alex", localPlayerName = "Alex"))
    }

    @Test
    fun `an unlisted joiner is not kicked`() {
        assertNull(plan(entry = null))
    }

    @Test
    fun `auto kick disabled means no plan`() {
        assertNull(plan(autoKick = false))
    }

    @Test
    fun `an unparsable stored timestamp falls back to now`() {
        assertEquals(
            """Kicking Steve, reason: "You are on the block list" (added at 2026-11-26 00:00 UTC+0000)""",
            plan(entry = entry(addedAt = "not-a-timestamp"))?.message,
        )
    }

    @Test
    fun `the stored reason is passed through when informing`() {
        assertEquals(
            """Kicking Steve, reason: "cheating" (added at 2026-11-25 10:32 UTC+0000)""",
            plan(entry = entry(reason = "cheating"))?.message,
        )
    }
}
