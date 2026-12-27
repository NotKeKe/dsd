package com.notkeke.dsd.mc

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.core.util.Clock
import com.notkeke.dsd.leap.LeapFeature
import com.notkeke.dsd.qol.HypixelAddress
import com.notkeke.dsd.qol.QolFeature
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.multiplayer.ClientLevel
import org.slf4j.LoggerFactory

/**
 * Minecraft glue for QOL's TPS lag detector.
 *
 * * The approved time-packet mixin ([com.notkeke.dsd.mc.mixin.LagDetectorTimePacketMixin]) calls
 *   [onServerTimePacket] from the `ClientboundSetTimePacket` handler.
 * * [ClientTickEvents] polls the open sync interval so a completely frozen server is still caught.
 * * Only Hypixel, with a live world/player and a tracked party, may feed the detector or send a
 *   party-chat message. Every other condition (including leaving a party or switching worlds)
 *   resets it so stale gaps never alert later.
 *
 * All decisions belong to `com.notkeke.dsd.qol`; this object only translates game state and
 * installs the `/pc` sender. No exception escapes its hooks.
 */
object McLagDetector {

    private val logger = LoggerFactory.getLogger(McLagDetector::class.java)

    private var registered = false
    private var lastLevel: ClientLevel? = null
    private var wasEligible = false

    fun register() {
        if (registered) return
        registered = true

        QolFeature.installOutput { message -> McChat.sendCommand("pc $message") }
        QolFeature.installPingSource { currentPingMs() }
        ClientTickEvents.END_CLIENT_TICK.register { onClientTick() }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> resetWorld() }
    }

    /** Called by the time-packet mixin for every received `ClientboundSetTimePacket`. */
    fun onServerTimePacket() {
        runCatching {
            val level = Dsd.mc.level
            if (level == null || Dsd.mc.player == null) {
                resetWorld()
                return
            }
            syncLevel(level)
            if (!isEligible()) return
            wasEligible = true
            QolFeature.onServerTimePacket(Clock.SYSTEM.nowMillis())
        }.onFailure { error -> logger.warn("[DSD] lag detector packet hook failed", error) }
    }

    private fun onClientTick() {
        runCatching {
            val level = Dsd.mc.level
            if (level == null || Dsd.mc.player == null) {
                resetWorld()
                return
            }
            syncLevel(level)
            if (!isEligible()) return
            wasEligible = true
            QolFeature.onTick(Clock.SYSTEM.nowMillis())
        }.onFailure { error -> logger.warn("[DSD] lag detector tick hook failed", error) }
    }

    private fun syncLevel(level: ClientLevel) {
        if (lastLevel === level) return
        lastLevel = level
        wasEligible = false
        QolFeature.onWorldUnload()
    }

    private fun resetWorld() {
        lastLevel = null
        wasEligible = false
        QolFeature.onWorldUnload()
    }

    private fun isEligible(): Boolean {
        val ok = HypixelAddress.isHypixel(Dsd.mc.connection?.serverData?.ip) &&
            LeapFeature.party.isInParty
        if (!ok && wasEligible) {
            wasEligible = false
            QolFeature.onWorldUnload()
        }
        return ok
    }

    /**
     * Vanilla's tab-list ping for the local player, in milliseconds; `null` before the server has
     * sent a player-info update. The QOL formatter renders an unknown ping as `?`.
     */
    private fun currentPingMs(): Int? {
        val player = Dsd.mc.player ?: return null
        return Dsd.mc.connection?.getPlayerInfo(player.uuid)?.latency
    }
}
