package com.notkeke.dsd.core.chat

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ChatRouterTest {

    private val router = ChatRouter()

    @Test
    fun `party finder joins are parsed without the log marker`() {
        val routed = router.route("Party Finder > keke joined the dungeon group! (Healer Level 30)")
        val event = routed!!.events.single()
        assertEquals(ChatEvent.PartyFinderJoin("keke", "Healer", 30), event)
        assertEquals("Party Finder > keke joined the dungeon group! (Healer Level 30)", routed.text)
    }

    @Test
    fun `party finder joins with a rank prefix are parsed`() {
        val routed = router.route("Party Finder > [MVP+] keke joined the dungeon group! (Berserk Level 41)")
        assertEquals(ChatEvent.PartyFinderJoin("keke", "Berserk", 41), routed!!.events.single())
    }

    @Test
    fun `leap teleports are parsed`() {
        val routed = router.route("You have teleported to NotKeKe!")
        assertEquals(ChatEvent.TeleportedTo("NotKeKe"), routed!!.events.single())
    }

    @Test
    fun `formatting codes do not prevent a match`() {
        val routed = router.route("§r§aParty Finder > keke joined the dungeon group! (Mage Level 12)")
        assertEquals(ChatEvent.PartyFinderJoin("keke", "Mage", 12), routed!!.events.single())
    }

    @Test
    fun `unmatched lines still expose their text for listener features`() {
        val routed = router.route("[MVP+] Steve: hello")
        assertTrue(routed!!.events.isEmpty())
        assertEquals("[MVP+] Steve: hello", routed.text)
    }

    @Test
    fun `only the first matching pattern fires`() {
        val routed = router.route("You have teleported to keke!")
        assertEquals(1, routed!!.events.size)
    }

    @Test
    fun `blank lines route to null`() {
        assertNull(router.route("   "))
        assertNull(router.route(""))
    }

    @Test
    fun `group chat and other systems are not mistaken for party finder`() {
        val routed = router.route("Guild > Steve: Party Finder > nope joined the dungeon group! (Mage Level 1)")
        assertTrue(routed!!.events.isEmpty(), "the anchor must be the start of the message")
    }
}
