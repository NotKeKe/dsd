package com.notkeke.dsd.block

import com.notkeke.dsd.core.config.BlockEntry
import com.notkeke.dsd.core.text.ClickAction
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

class ManualKickNoticeTest {

    private val addedAt: Instant = Instant.parse("2026-11-25T10:32:09Z")

    private fun notice(reason: String = "cheating") =
        ManualKickNotice.build(
            playerName = "Steve",
            entry = BlockEntry(uuid = "uuid-1", name = "steve", reason = reason, addedAt = addedAt.toString()),
            addedAt = addedAt,
        )

    @Test
    fun `the notice has the exact requested sentence`() {
        assertEquals(
            "DSD(Block list)> Steve is in your block list. See reason. Click HERE to kick user.",
            notice().plain,
        )
    }

    @Test
    fun `only the word reason is hoverable and only HERE is clickable`() {
        val text = notice()

        assertEquals(listOf("reason"), text.spans.filter { it.hover.isNotEmpty() }.map { it.text })
        assertEquals(listOf("HERE"), text.spans.filter { it.click != null }.map { it.text })
        assertTrue(text.spans.single { it.text == "reason" }.style.underlined)
        assertTrue(text.spans.single { it.text == "HERE" }.style.underlined)
    }

    @Test
    fun `hovering reason shows the stored reason and when the player was added`() {
        val hover = notice("cheating").spans.single { it.text == "reason" }.hover

        assertEquals(
            listOf(
                "Reason: cheating",
                "Added at 2026-11-25 10:32 UTC+0000",
            ),
            hover.map { it.plain },
        )
    }

    @Test
    fun `a blank reason falls back to the default wording in the tooltip`() {
        val hover = notice("   ").spans.single { it.text == "reason" }.hover

        assertEquals("Reason: You are on the block list", hover.first().plain)
    }

    @Test
    fun `HERE arms a local click action for the joiner`() {
        val here = notice().spans.single { it.text == "HERE" }

        assertEquals(ClickAction.ClientAction("block.manual-kick.steve"), here.click)
        assertEquals("block.manual-kick.steve", ManualKickNotice.clickId(" Steve "))
    }
}
