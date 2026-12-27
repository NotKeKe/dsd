package com.notkeke.dsd.block

import com.notkeke.dsd.core.config.BlockEntry
import com.notkeke.dsd.core.config.BlockKickMode
import com.notkeke.dsd.core.text.ClickAction
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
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
        mode: BlockKickMode = BlockKickMode.AUTO,
        sendKickLine: Boolean = true,
        informReason: Boolean = true,
    ) = AutoKickPlanner.plan(
        playerName = playerName,
        localPlayerName = localPlayerName,
        entry = entry,
        mode = mode,
        sendKickLine = sendKickLine,
        informReason = informReason,
        now = now,
    )

    @Test
    fun `a blocked joiner is announced and kicked`() {
        assertEquals(
            KickPlan.Auto(
                message = """Kicking Steve, reason: "You are on the block list" (added at 2026-11-25 10:32 UTC+0000)""",
                kickCommand = "party kick Steve",
            ),
            plan(),
        )
    }

    @Test
    fun `no kick line is produced when sendKickLine is off`() {
        assertEquals(KickPlan.Auto(message = null, kickCommand = "party kick Steve"), plan(sendKickLine = false))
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
    fun `off mode means no plan`() {
        assertNull(plan(mode = BlockKickMode.OFF))
    }

    @Test
    fun `manual mode returns the clickable notice and can turn the kick line off`() {
        val plan = assertInstanceOf(KickPlan.Manual::class.java, plan(mode = BlockKickMode.MANUAL, sendKickLine = false, informReason = false))

        assertNull(plan.message)
        assertEquals(
            "DSD(Block list)> Steve is in your block list. See reason. Click HERE to kick user.",
            plan.notice.plain,
        )
        val clickable = plan.notice.spans.filter { it.click != null }
        assertEquals(listOf("HERE"), clickable.map { it.text })
        assertEquals(ClickAction.ClientAction("block.manual-kick.steve"), clickable.single().click)
        assertEquals("block.manual-kick.steve", plan.clickId)
        assertEquals("party kick Steve", plan.kickCommand)
    }

    @Test
    fun `manual mode sends the kick line when it is enabled`() {
        val plan = assertInstanceOf(KickPlan.Manual::class.java, plan(mode = BlockKickMode.MANUAL, entry = entry(reason = "cheating")))

        assertEquals(
            """Kicking Steve, reason: "cheating" (added at 2026-11-25 10:32 UTC+0000)""",
            plan.message,
        )
    }

    @Test
    fun `manual mode kick line obeys informReason`() {
        val plan = assertInstanceOf(KickPlan.Manual::class.java, plan(mode = BlockKickMode.MANUAL, entry = entry(reason = "cheating"), informReason = false))

        assertEquals(
            """Kicking Steve, reason: "You are on the block list" (added at 2026-11-25 10:32 UTC+0000)""",
            plan.message,
        )
    }

    @Test
    fun `manual mode never acts for the local player or an unlisted joiner`() {
        assertNull(plan(mode = BlockKickMode.MANUAL, playerName = "alex", localPlayerName = "Alex"))
        assertNull(plan(mode = BlockKickMode.MANUAL, entry = null))
    }

    @Test
    fun `an unparsable stored timestamp falls back to now`() {
        assertEquals(
            """Kicking Steve, reason: "You are on the block list" (added at 2026-11-26 00:00 UTC+0000)""",
            (plan(entry = entry(addedAt = "not-a-timestamp")) as KickPlan.Auto).message,
        )
    }

    @Test
    fun `the stored reason is passed through when informing`() {
        assertEquals(
            """Kicking Steve, reason: "cheating" (added at 2026-11-25 10:32 UTC+0000)""",
            (plan(entry = entry(reason = "cheating")) as KickPlan.Auto).message,
        )
    }
}
