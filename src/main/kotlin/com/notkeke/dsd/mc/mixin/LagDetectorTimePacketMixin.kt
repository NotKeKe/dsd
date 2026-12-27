package com.notkeke.dsd.mc.mixin

import com.notkeke.dsd.mc.McLagDetector
import net.minecraft.client.multiplayer.ClientPacketListener
import net.minecraft.network.protocol.game.ClientboundSetTimePacket
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo

/**
 * The second approved client mixin (`docs/spec/qol.md`, `AGENTS.md` §1): observes the arrival of
 * the server's every-20-ticks time sync, which is how server TPS is measured without log files.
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
}
