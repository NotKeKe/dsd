package com.notkeke.dsd.core.chat

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class ChatNormalizerTest {

    @Test
    fun `strips formatting codes`() {
        assertEquals("Party Finder > keke joined", ChatNormalizer.strip("§a§lParty Finder§r > keke joined"))
    }

    @Test
    fun `normalises whitespace`() {
        assertEquals("hello", ChatNormalizer.normalize("  §r hello \n"))
    }

    @Test
    fun `extracts the content after the log marker`() {
        assertEquals(
            "[MVP+] Steve: hi",
            ChatNormalizer.chatContent("[CHAT] [MVP+] Steve: hi"),
        )
        assertEquals(
            "Starting in 3 seconds.",
            ChatNormalizer.chatContent("[CHAT] Starting in 3 seconds."),
        )
    }

    @Test
    fun `content without a marker is returned as-is`() {
        assertEquals("You have teleported to Steve!", ChatNormalizer.chatContent("You have teleported to Steve!"))
    }

    @Test
    fun `formatting is stripped from the content`() {
        assertEquals(
            "Party Finder > keke joined the dungeon group! (Healer Level 30)",
            ChatNormalizer.chatContent("[CHAT] §r§aParty Finder > keke joined the dungeon group! (Healer Level 30)"),
        )
    }

    @Test
    fun `blank content is null`() {
        assertNull(ChatNormalizer.chatContent("[CHAT]   "))
        assertNull(ChatNormalizer.chatContent(""))
        assertNull(ChatNormalizer.chatContent("§r"))
    }
}
