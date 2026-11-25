package com.notkeke.dsd.block

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import java.time.Instant

class KickLineTest {

    private val addedAt: Instant = Instant.parse("2026-11-25T10:32:09Z")

    @Test
    fun `a missing reason falls back to the default`() {
        assertEquals(
            """Kicking steve, reason: "You are on the block list" (added at 2026-11-25 10:32 UTC+0000)""",
            KickLine.text("steve", null, informReason = true, addedAt = addedAt),
        )
        assertEquals(
            """Kicking steve, reason: "You are on the block list" (added at 2026-11-25 10:32 UTC+0000)""",
            KickLine.text("steve", "   ", informReason = true, addedAt = addedAt),
        )
    }

    @Test
    fun `the stored reason is used when informing is enabled`() {
        assertEquals(
            """Kicking steve, reason: "cheating" (added at 2026-11-25 10:32 UTC+0000)""",
            KickLine.text("steve", "cheating", informReason = true, addedAt = addedAt),
        )
    }

    @Test
    fun `informing disabled hides the stored reason`() {
        assertEquals(
            """Kicking steve, reason: "You are on the block list" (added at 2026-11-25 10:32 UTC+0000)""",
            KickLine.text("steve", "cheating", informReason = false, addedAt = addedAt),
        )
    }

    @Test
    fun `the timestamp is rendered in UTC`() {
        assertEquals(
            """Kicking alex, reason: "You are on the block list" (added at 2026-11-25 18:32 UTC+0000)""",
            KickLine.text("alex", "", informReason = true, addedAt = Instant.parse("2026-11-25T18:32:59Z")),
        )
    }
}
