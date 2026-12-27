package com.notkeke.dsd.qol

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** Only official Hypixel hosts may ever trigger the party-chat lag alert. */
class HypixelAddressTest {

    @Test
    fun `official hypixel hosts are accepted with optional port and case`() {
        listOf(
            "hypixel.net",
            "mc.hypixel.net",
            "PLAY.HYPIXEL.NET",
            "mc.hypixel.net:25565",
            "  mc.hypixel.net  ",
        ).forEach { address ->
            assertTrue(HypixelAddress.isHypixel(address), "expected Hypixel host: $address")
        }
    }

    @Test
    fun `lookalikes singleplayer and missing addresses are rejected`() {
        listOf(
            null,
            "",
            "   ",
            "localhost",
            "localhost:25565",
            "example.com",
            "not-hypixel.net",
            "hypixel.net.evil.com",
            "evilhypixel.net",
            "hypixel.network",
        ).forEach { address ->
            assertFalse(HypixelAddress.isHypixel(address), "must not treat as Hypixel: $address")
        }
    }
}
