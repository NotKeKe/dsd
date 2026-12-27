package com.notkeke.dsd.mc.mixin

import com.notkeke.dsd.mc.McLagDetector
import net.minecraft.client.multiplayer.ClientPacketListener
import net.minecraft.network.protocol.ping.ClientboundPongResponsePacket
import net.minecraft.network.protocol.game.ClientboundSetTimePacket
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

/**
 * The second approved client mixin (`docs/spec/qol.md`, `AGENTS.md` §1): observes the arrival of
 * the server's every-20-ticks time sync (for TPS) and pong responses (for real play-state ping),
 * which is how the QOL lag detector works without log files.
 *
 * Glue only: the adapter checks the Hypixel/party/world gate and forwards one timestamp to the pure
 * QOL feature. Never cancels the vanilla handler, never touches its packet, and swallows any
 * unexpected failure so this hook cannot affect the game.
 */
@Mixin(ClientPacketListener::class)
abstract class LagDetectorTimePacketMixin {

    @Suppress("UNUSED_PARAMETER")
    // TAIL, not HEAD: `handleSetTime` first calls PacketUtils.ensureRunningOnSameThread, which throws
    // RunningOnDifferentThreadException and reschedules the packet on the client thread. Injecting at
    // HEAD would touch the detector from the Netty thread; TAIL only runs once the vanilla handler
    // completed on the client thread.
    @Inject(method = ["handleSetTime"], at = [At("TAIL")])
    private fun dsdOnServerTimePacket(packet: ClientboundSetTimePacket, ci: CallbackInfo) {
        try {
            McLagDetector.onServerTimePacket()
        } catch (_: Throwable) {
            // The adapter already guards its work; this is the mixin-level no-escape guarantee.
        }
    }

    @Suppress("UNUSED_PARAMETER")
    @Inject(method = ["handlePongResponse"], at = [At("TAIL")])
    private fun dsdOnPongResponse(packet: ClientboundPongResponsePacket, ci: CallbackInfo) {
        try {
            McLagDetector.onPongResponse(packet.time())
        } catch (_: Throwable) {
            // Same no-escape guarantee as the time-packet hook.
        }
    }
}
