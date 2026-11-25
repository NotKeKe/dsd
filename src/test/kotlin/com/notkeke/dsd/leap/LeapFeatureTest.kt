package com.notkeke.dsd.leap

import com.notkeke.dsd.core.chat.ChatBus
import com.notkeke.dsd.core.config.ConfigStore
import com.notkeke.dsd.core.config.LeapChannel
import com.notkeke.dsd.core.config.LeapSorting
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Wiring of the leap feature, from `docs/spec/leap.md` §6 (manual-leap announcement) and §2 (sorting).
 *
 * The feature owns the tab-list roster and reacts to [ChatBus] events; the Minecraft-specific parts
 * (tab list source, overlay) are installed by the `mc/` layer.
 */
class LeapFeatureTest {

    @TempDir
    lateinit var directory: Path

    private lateinit var store: ConfigStore
    private lateinit var bus: ChatBus
    private val sent = mutableListOf<Pair<LeapChannel, String>>()

    private val teammates = listOf(
        "[1] Bob (Tank V)",
        "[1] Abe (Archer V)",
    )

    @BeforeEach
    fun setUp() {
        store = ConfigStore(directory.resolve("config.json"))
        bus = ChatBus()
        sent.clear()
        LeapFeature.init(store, bus)
        LeapFeature.installOutput { channel, message -> sent += channel to message }
        LeapFeature.updateTeammates(teammates, localPlayerName = "Me")
    }

    @Test
    fun `announces a manual teleport to the party channel`() {
        store.update {
            it.leap.announceOnManualLeap = true
            it.leap.channel = LeapChannel.PARTY
        }

        bus.publish("You have teleported to Abe!")

        assertEquals(listOf(LeapChannel.PARTY to "Leaped to Abe"), sent)
    }

    @Test
    fun `announces to plain chat when configured`() {
        store.update {
            it.leap.announceOnManualLeap = true
            it.leap.channel = LeapChannel.CHAT
        }

        bus.publish("You have teleported to Abe!")

        assertEquals(listOf(LeapChannel.CHAT to "Leaped to Abe"), sent)
    }

    @Test
    fun `uses the configured template`() {
        store.update {
            it.leap.announceOnManualLeap = true
            it.leap.template = "leap -> {name} {0}"
        }

        bus.publish("You have teleported to Abe!")

        assertEquals(listOf(LeapChannel.PARTY to "leap -> Abe {0}"), sent)
    }

    @Test
    fun `stays silent when the option is off`() {
        bus.publish("You have teleported to Abe!")

        assertTrue(sent.isEmpty())
    }

    @Test
    fun `stays silent outside a dungeon`() {
        store.update { it.leap.announceOnManualLeap = true }
        LeapFeature.updateTeammates(emptyList(), localPlayerName = "Me")

        bus.publish("You have teleported to Abe!")

        assertTrue(sent.isEmpty())
    }

    @Test
    fun `sends nothing when the template renders blank`() {
        store.update {
            it.leap.announceOnManualLeap = true
            it.leap.template = "   "
        }

        bus.publish("You have teleported to Abe!")

        assertTrue(sent.isEmpty())
    }

    @Test
    fun `a failing output never escapes the chat handler`() {
        store.update { it.leap.announceOnManualLeap = true }
        LeapFeature.installOutput { _, _ -> error("boom") }

        assertDoesNotThrow { bus.publish("You have teleported to Abe!") }
    }

    @Test
    fun `the party tracker is fed from the same chat bus`() {
        bus.publish("Bob joined the party.")

        assertEquals(listOf("Bob"), LeapFeature.party.members)
        assertTrue(LeapFeature.party.isInParty)
    }

    @Test
    fun `teammates exclude the local player`() {
        val names = LeapFeature.currentTeammates().map { it.name }

        assertEquals(listOf("Bob", "Abe"), names)
    }

    @Test
    fun `slots follow the configured sorting`() {
        store.update { it.leap.sorting = LeapSorting.NONE }
        assertEquals(
            listOf("Bob", "Abe", "Empty", "Empty"),
            LeapFeature.slots().map { it.name },
        )

        store.update { it.leap.sorting = LeapSorting.ODIN }
        assertEquals(
            listOf("Abe", "Empty", "Empty", "Bob"),
            LeapFeature.slots().map { it.name },
        )
    }

    @Test
    fun `custom sorting uses the configured order`() {
        store.update {
            it.leap.sorting = LeapSorting.CUSTOM
            it.leap.customOrder = mutableListOf("bob", "abe")
        }

        assertEquals(listOf("Bob", "Abe", "Empty", "Empty"), LeapFeature.slots().map { it.name })
    }

    @Test
    fun `a world unload forgets the roster and the party`() {
        LeapFeature.onWorldUnload()

        assertTrue(LeapFeature.currentTeammates().isEmpty())
        assertTrue(LeapFeature.slots().all { it.isEmpty })
        assertTrue(LeapFeature.party.members.isEmpty())
    }
}
