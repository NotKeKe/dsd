package com.notkeke.dsd.mc

import com.notkeke.dsd.core.config.BlockEntry
import com.notkeke.dsd.block.ManualKickNotice
import com.notkeke.dsd.core.text.ClickAction
import com.notkeke.dsd.core.text.Span
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertInstanceOf
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.time.Instant

class McTextAdapterTest {

    @Test
    fun `a client click action becomes a locally handled click event`() {
        val component = McTextAdapter.toComponent(
            Span("HERE", click = ClickAction.ClientAction("block.manual-kick.steve")),
        )

        assertEquals("HERE", component.string)
        val click = assertInstanceOf(ClientClickEvent::class.java, component.style.clickEvent)
        assertEquals("block.manual-kick.steve", click.id)
    }

    @Test
    fun `the manual notice still carries its hover lines on the reason span`() {
        val notice = ManualKickNotice.build(
            "Steve",
            BlockEntry("uuid-1", "steve", "cheating", "2026-11-25T10:32:09Z"),
            Instant.parse("2026-11-25T10:32:09Z"),
        )

        val component = McTextAdapter.toComponent(notice)
        assertEquals(notice.plain, component.string)

        val reason = notice.spans.single { it.text == "reason" }
        val reasonComponent = McTextAdapter.toComponent(reason)
        assertTrue(reasonComponent.style.hoverEvent != null)
    }
}
