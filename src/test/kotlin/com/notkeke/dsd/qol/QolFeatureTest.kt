package com.notkeke.dsd.qol

import com.notkeke.dsd.core.config.ConfigStore
import org.junit.jupiter.api.Assertions.assertDoesNotThrow
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/** Wiring of the pure lag detector: live config, exact message, reset points and failure safety. */
class QolFeatureTest {

    @TempDir
    lateinit var directory: Path

    private lateinit var store: ConfigStore
    private val sent = mutableListOf<String>()

    @BeforeEach
    fun setUp() {
        store = ConfigStore(directory.resolve("config.json"))
        sent.clear()
        QolFeature.init(store)
        QolFeature.installOutput { message -> sent += message }
    }

    @Test
    fun `low tps sends the exact dsd party message after the configured low duration`() {
        QolFeature.onServerTimePacket(0)
        assertTrue(sent.isEmpty(), "the first packet is only a baseline")

        store.update {
            it.qol.lagDetector.durationSeconds = 3
            it.qol.lagDetector.resendSeconds = 2
        }
        // The settings change starts a fresh baseline with the new duration.
        QolFeature.onServerTimePacket(1_000)
        QolFeature.onServerTimePacket(2_200)
        assertEquals(emptyList<String>(), sent)

        QolFeature.onTick(5_111)
        assertEquals(emptyList<String>(), sent, "3 seconds have not been exceeded yet")
        QolFeature.onTick(5_112)
        assertEquals(listOf("DSD> lag detected"), sent)

        QolFeature.onTick(7_111)
        assertEquals(1, sent.size, "resend interval has not elapsed")
        QolFeature.onTick(7_112)
        assertEquals(listOf("DSD> lag detected", "DSD> lag detected"), sent)
    }

    @Test
    fun `disabling the detector stops alerts and enabling again starts a fresh baseline`() {
        QolFeature.onServerTimePacket(0)
        QolFeature.onServerTimePacket(2_500)
        assertEquals(1, sent.size)

        store.update { it.qol.lagDetector.enabled = false }
        QolFeature.onServerTimePacket(4_000)
        QolFeature.onServerTimePacket(7_000)
        QolFeature.onTick(10_000)
        assertEquals(1, sent.size, "disabled detector must stay silent")

        store.update { it.qol.lagDetector.enabled = true }
        QolFeature.onServerTimePacket(11_000)
        assertEquals(1, sent.size, "first packet after enabling is only a baseline")
        QolFeature.onServerTimePacket(13_500)
        assertEquals(2, sent.size)
    }

    @Test
    fun `leaving the world forgets the old time packet baseline`() {
        QolFeature.onServerTimePacket(0)
        QolFeature.onWorldUnload()

        QolFeature.onServerTimePacket(5_000)
        assertTrue(sent.isEmpty(), "a long gap across a world change must not alert")
        QolFeature.onServerTimePacket(7_500)
        assertEquals(listOf("DSD> lag detected"), sent)
    }

    @Test
    fun `a failing output sink cannot escape the game hooks`() {
        QolFeature.installOutput { error("chat unavailable") }
        QolFeature.onServerTimePacket(0)

        assertDoesNotThrow { QolFeature.onServerTimePacket(2_500) }
        assertDoesNotThrow { QolFeature.onTick(3_000) }
    }

    @Test
    fun `the party message is exactly the required dsd line`() {
        assertEquals("DSD> lag detected", QolFeature.LAG_MESSAGE)
    }
}
