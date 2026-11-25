package com.notkeke.dsd.parity

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import com.notkeke.dsd.core.chat.ChatEvent
import com.notkeke.dsd.core.chat.ChatRouter

/**
 * Golden parity tests for the chat surface documented in `docs/spec/stats.md` §1 and
 * `docs/spec/leap.md` §6.
 *
 * DSD tailed `latest.log`, so its triggers were written against the text after the `[CHAT]` marker
 * and after legacy `§` formatting codes. The port reads live chat, but the same normalised text must
 * reach the triggers so saved auto-fill triggers and player names keep matching.
 */
class ChatParityTest {

    private val router = ChatRouter()

    @Test
    fun `party finder join without a rank is a stats trigger`() {
        val routed = router.route("Party Finder > ParityTester joined the dungeon group! (Mage Level 25)")

        assertEquals(
            ChatEvent.PartyFinderJoin(playerName = "ParityTester", dungeonClass = "Mage", level = 25),
            routed!!.event,
        )
        assertEquals(
            "Party Finder > ParityTester joined the dungeon group! (Mage Level 25)",
            routed.text,
        )
    }

    @Test
    fun `party finder join with a rank prefix is a stats trigger`() {
        val routed = router.route("Party Finder > [MVP+] ParityTester joined the dungeon group! (Berserk Level 41)")

        assertEquals(
            ChatEvent.PartyFinderJoin(playerName = "ParityTester", dungeonClass = "Berserk", level = 41),
            routed!!.event,
        )
    }

    @Test
    fun `multi digit levels are parsed without truncation`() {
        val routed = router.route("Party Finder > ParityTester joined the dungeon group! (Tank Level 50)")

        assertEquals(50, (routed!!.event as ChatEvent.PartyFinderJoin).level)
    }

    @Test
    fun `teleport message is a leap trigger`() {
        val routed = router.route("You have teleported to ParityTester!")

        assertEquals(ChatEvent.TeleportedTo("ParityTester"), routed!!.event)
    }

    @Test
    fun `the chat log marker is consumed, not matched`() {
        val raw = "2026-11-25 10:32:09 [Render thread/INFO]: [CHAT] Party Finder > ParityTester joined the dungeon group! (Healer Level 30)"

        val routed = router.route(raw)

        assertEquals(
            ChatEvent.PartyFinderJoin(playerName = "ParityTester", dungeonClass = "Healer", level = 30),
            routed!!.event,
        )
        assertEquals("Party Finder > ParityTester joined the dungeon group! (Healer Level 30)", routed.text)
    }

    @Test
    fun `legacy formatting codes are stripped before matching`() {
        val routed = router.route("§r§aParty Finder > §bParityTester §r§ejoined the dungeon group! §7(Archer Level 12)")

        // `§` codes may split runs, but the normalised text must be plain.
        assertEquals("Party Finder > ParityTester joined the dungeon group! (Archer Level 12)", routed!!.text)
        assertEquals(
            ChatEvent.PartyFinderJoin(playerName = "ParityTester", dungeonClass = "Archer", level = 12),
            routed.event,
        )
    }

    @Test
    fun `the party finder anchor is the start of the message`() {
        val routed = router.route("Guild > ParityTester: Party Finder > ParityTester joined the dungeon group! (Mage Level 1)")

        assertTrue(routed!!.events.isEmpty(), "a quoted party-finder line is not a real join")
    }

    @Test
    fun `other chat systems do not produce stats or leap events`() {
        val routed = router.route("[MVP+] ParityTester: hello party")

        assertTrue(routed!!.events.isEmpty())
        assertEquals("[MVP+] ParityTester: hello party", routed.text)
    }

    @Test
    fun `blank lines carry no text and no event`() {
        assertNull(router.route(""))
        assertNull(router.route("   "))
    }
}
