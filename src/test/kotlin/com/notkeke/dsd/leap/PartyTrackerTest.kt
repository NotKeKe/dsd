package com.notkeke.dsd.leap

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

/**
 * Party chat tracking, from `docs/spec/leap.md` §7.
 *
 * The chat lines come from Odin's `PartyUtils` regex list (BSD-3-Clause, see NOTICE); the tracker is
 * pure so the rules can be tested without a client.
 */
class PartyTrackerTest {

    private fun tracker(localName: String? = "Me") = PartyTracker { localName }

    @Test
    fun `starts out not in a party`() {
        val party = tracker()

        assertFalse(party.isInParty)
        assertTrue(party.members.isEmpty())
        assertNull(party.partyLeader)
    }

    @Test
    fun `joining your own party adds both players and records the leader`() {
        val party = tracker()

        party.onChat("You have joined Keke's party!")

        assertTrue(party.isInParty)
        assertEquals(listOf("Keke", "Me"), party.members)
        assertEquals("Keke", party.partyLeader)
        assertTrue(party.isLeader("Keke"))
        assertFalse(party.isLeader("Me"))
    }

    @Test
    fun `another player joining is added`() {
        val party = tracker()

        party.onChat("Bob joined the party.")

        assertEquals(listOf("Bob"), party.members)
        assertTrue(party.isInParty)
    }

    @Test
    fun `a player leaving is removed`() {
        val party = tracker()
        party.onChat("Bob joined the party.")

        party.onChat("Bob has left the party.")

        assertTrue(party.members.isEmpty())
        assertFalse(party.isInParty)
        assertNull(party.partyLeader)
    }

    @Test
    fun `the last member leaving disbands the party`() {
        val party = tracker()
        party.onChat("You have joined Keke's party!")

        party.onChat("Me has left the party.")
        party.onChat("Keke has left the party.")

        assertFalse(party.isInParty)
        assertTrue(party.members.isEmpty())
    }

    @Test
    fun `a kicked player is removed`() {
        val party = tracker()
        party.onChat("Bob joined the party.")
        party.onChat("Alice joined the party.")

        party.onChat("Bob has been removed from the party.")

        assertEquals(listOf("Alice"), party.members)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "Kicked Bob because they were offline.",
            "Bob was removed from your party because they disconnected.",
        ],
    )
    fun `kick variants remove the player`(line: String) {
        val party = tracker()
        party.onChat("Bob joined the party.")

        party.onChat(line)

        assertTrue(party.members.isEmpty())
    }

    @Test
    fun `a transfer promotes the new leader without removing anyone`() {
        val party = tracker()

        party.onChat("The party was transferred to Bob by Keke")

        assertEquals("Bob", party.partyLeader)
        assertEquals(listOf("Bob", "Keke"), party.members)
    }

    @Test
    fun `a transfer after the leader left promotes and removes`() {
        val party = tracker()
        party.onChat("Keke joined the party.")
        party.onChat("Bob joined the party.")

        party.onChat("The party was transferred to Bob because Keke left")

        assertEquals("Bob", party.partyLeader)
        assertEquals(listOf("Bob"), party.members)
    }

    @Test
    fun `a leader disconnect records the leader`() {
        val party = tracker()

        party.onChat("The party leader, Keke has disconnected, they have 5 minutes to rejoin before the party is disbanded.")

        assertEquals("Keke", party.partyLeader)
    }

    @Test
    fun `a leader rejoin records the leader`() {
        val party = tracker()

        party.onChat("The party leader Keke has rejoined.")

        assertEquals("Keke", party.partyLeader)
        assertTrue(party.isInParty)
    }

    @Test
    fun `party chat adds the speaker`() {
        val party = tracker()

        party.onChat("Party > [MVP+] Bob: hello there")

        assertEquals(listOf("Bob"), party.members)
        assertTrue(party.isInParty)
    }

    @Test
    fun `an invite records the inviter as leader`() {
        val party = tracker()

        party.onChat("[MVP+] Keke invited Bob to the party! They have 60 seconds to accept.")

        assertEquals(listOf("Keke"), party.members)
        assertEquals("Keke", party.partyLeader)
    }

    @Test
    fun `the party list line adds every member and the leader`() {
        val party = tracker()

        party.onChat("Party Leader: [MVP+] Keke \u25cf")
        party.onChat("Party Moderators: Bob \u25cf [VIP] Alice")
        party.onChat("Party Members: Dan \u25cf Eve")

        assertEquals(listOf("Keke", "Bob", "Alice", "Dan", "Eve"), party.members)
        assertEquals("Keke", party.partyLeader)
    }

    @Test
    fun `the partying-with line adds everyone`() {
        val party = tracker()

        party.onChat("You'll be partying with: Bob, [VIP] Alice")

        assertEquals(listOf("Bob", "Alice"), party.members)
    }

    @Test
    fun `queueing in the party finder adds the local player`() {
        val party = tracker("Me")

        party.onChat("Party Finder > Your party has been queued in the dungeon finder!")

        assertEquals(listOf("Me"), party.members)
        assertEquals("Me", party.partyLeader)
        assertTrue(party.isLeader("Me"))
    }

    @Test
    fun `a dungeon group join adds the player`() {
        val party = tracker()

        party.onChat("Party Finder > Bob joined the dungeon group! (Archer Level 30)")

        assertEquals(listOf("Bob"), party.members)
    }

    @Test
    fun `a kuudra group join adds the player`() {
        val party = tracker()

        party.onChat("Party Finder > [MVP+] Bob joined the group! (Combat Level 30)")

        assertEquals(listOf("Bob"), party.members)
    }

    @ParameterizedTest
    @ValueSource(
        strings = [
            "Bob has disbanded the party!",
            "You have been kicked from the party by Bob",
            "The party was disbanded because all invites expired and the party was empty.",
            "The party was disbanded because the party leader disconnected.",
            "You left the party.",
            "You are not currently in a party.",
        ],
    )
    fun `disband lines reset the party`(line: String) {
        val party = tracker()
        party.onChat("You have joined Keke's party!")

        party.onChat(line)

        assertFalse(party.isInParty)
        assertTrue(party.members.isEmpty())
        assertNull(party.partyLeader)
    }

    @Test
    fun `formatting codes are ignored`() {
        val party = tracker()

        party.onChat("\u00a7dParty > \u00a7b[MVP+] Bob\u00a7f: hi")

        assertEquals(listOf("Bob"), party.members)
    }

    @Test
    fun `a repeated join does not duplicate the member`() {
        val party = tracker()

        party.onChat("Bob joined the party.")
        party.onChat("Bob joined the party.")

        assertEquals(listOf("Bob"), party.members)
    }

    @Test
    fun `unrelated chat lines change nothing`() {
        val party = tracker()
        party.onChat("Bob joined the party.")

        party.onChat("Party (2)")
        party.onChat("Dungeon: The Catacombs (F7)")
        party.onChat("Keke: hello")

        assertEquals(listOf("Bob"), party.members)
    }
}
