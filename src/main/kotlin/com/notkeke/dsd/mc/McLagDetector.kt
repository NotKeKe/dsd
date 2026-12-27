package com.notkeke.dsd.mc

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.core.util.Clock
import com.notkeke.dsd.leap.LeapFeature
import com.notkeke.dsd.qol.HypixelAddress
import com.notkeke.dsd.qol.PingTracker
import com.notkeke.dsd.qol.QolFeature
import com.notkeke.dsd.qol.TpsMeter
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.network.protocol.ping.ServerboundPingRequestPacket
import org.slf4j.LoggerFactory

/**
 * Minecraft glue for QOL's TPS lag detector.
 *
 * * The approved packet mixin ([com.notkeke.dsd.mc.mixin.LagDetectorTimePacketMixin]) calls
 *   [onServerTimePacket] from the `ClientboundSetTimePacket` handler and [onPongResponse] from
 *   `ClientboundPongResponsePacket`.
 * * [ClientTickEvents] polls the open sync interval so a completely frozen server is still caught.
 *   It also sends periodic play-state ping requests; pongs measure real RTT for alerts and commands.
 * * TPS and ping measurement are always-on while a world/player exists, so `/dsd tps` and
 *   `/dsd ping` work even outside a party or with the alert toggle/config off.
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
    private val pingTracker = PingTracker()
    private val tpsMeter = TpsMeter()

    fun register() {
        if (registered) return
        registered = true

        QolFeature.installOutput { message -> McChat.sendCommand("pc $message") }
        QolFeature.installPingSource { pingTracker.currentPingMs }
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
            val now = Clock.SYSTEM.nowMillis()
            tpsMeter.onServerTimePacket(now)
            if (!isEligible()) return
            wasEligible = true
            QolFeature.onServerTimePacket(now)
        }.onFailure { error -> logger.warn("[DSD] lag detector packet hook failed", error) }
    }

    /**
     * Called by the packet mixin for every `ClientboundPongResponsePacket`. May arrive off the
     * client thread, so the request-id match is forwarded to the client thread.
     */
    fun onPongResponse(requestTime: Long) {
        val receivedAt = Clock.SYSTEM.nowMillis()
        runCatching {
            Dsd.mc.execute {
                runCatching { pingTracker.onPong(requestTime, receivedAt) }
                    .onFailure { logger.warn("[DSD] lag detector pong handling failed", it) }
            }
        }.onFailure { error -> logger.warn("[DSD] lag detector pong hook failed", error) }
    }

    private fun onClientTick() {
        runCatching {
            val level = Dsd.mc.level
            if (level == null || Dsd.mc.player == null) {
                resetWorld()
                return
            }
            syncLevel(level)
            val now = Clock.SYSTEM.nowMillis()
            drivePing(now)
            tpsMeter.onTick(now)
            if (!isEligible()) return
            wasEligible = true
            QolFeature.onTick(now)
        }.onFailure { error -> logger.warn("[DSD] lag detector tick hook failed", error) }
    }

    /** Latest play-state RTT in milliseconds for `/dsd ping`, or `null` when not measured yet. */
    fun currentPingMs(): Int? = pingTracker.currentPingMs

    /** Latest server TPS estimate for `/dsd tps`, or `null` before one sync interval completed. */
    fun currentTps(): Double? = tpsMeter.currentTps

    private fun drivePing(nowMs: Long) {
        val requestId = pingTracker.nextRequest(nowMs) ?: return
        Dsd.mc.connection?.send(ServerboundPingRequestPacket(requestId))
    }

    private fun syncLevel(level: ClientLevel) {
        if (lastLevel === level) return
        lastLevel = level
        wasEligible = false
        pingTracker.reset()
        tpsMeter.reset()
        QolFeature.onWorldUnload()
    }

    private fun resetWorld() {
        lastLevel = null
        wasEligible = false
        pingTracker.reset()
        tpsMeter.reset()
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
}
