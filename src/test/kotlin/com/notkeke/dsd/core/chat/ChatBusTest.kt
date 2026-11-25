package com.notkeke.dsd.core.chat

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ChatBusTest {

    private val received = mutableListOf<RoutedChat>()
    private val bus = ChatBus()

    @Test
    fun `publishes routed chat to every subscriber`() {
        val other = mutableListOf<RoutedChat>()
        bus.subscribe { received += it }
        bus.subscribe { other += it }

        bus.publish("Party Finder > keke joined the dungeon group! (Healer Level 30)")

        assertEquals(1, received.size)
        assertEquals(1, other.size)
        assertEquals(ChatEvent.PartyFinderJoin("keke", "Healer", 30), received.single().event)
    }

    @Test
    fun `blank lines are not published`() {
        bus.subscribe { received += it }
        bus.publish("   ")
        bus.publish("")
        assertTrue(received.isEmpty())
    }

    @Test
    fun `a throwing subscriber does not stop the others`() {
        bus.subscribe { error("boom") }
        bus.subscribe { received += it }

        bus.publish("You have teleported to NotKeKe!")

        assertEquals(ChatEvent.TeleportedTo("NotKeKe"), received.single().event)
    }

    @Test
    fun `subscriber can be removed`() {
        val subscription = bus.subscribe { received += it }
        subscription.close()
        bus.publish("You have teleported to NotKeKe!")
        assertTrue(received.isEmpty())
    }
}
