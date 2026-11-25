package com.notkeke.dsd.mc

import com.notkeke.dsd.Dsd
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Minimal tick-based delay used by feature wiring (the block list waits 5 ticks between the party
 * notice and `/party kick`).
 *
 * Kept in `mc/` so pure packages never see Fabric events: callers say "run this after n ticks" and
 * the adapter owns the client-tick listener. The listener is registered lazily on first use.
 */
object McScheduler {

    private class Task(var ticksLeft: Int, val action: () -> Unit)

    private val pending = CopyOnWriteArrayList<Task>()
    private val registerLock = Any()

    @Volatile
    private var registered = false

    fun afterTicks(ticks: Int, action: () -> Unit) {
        if (ticks <= 0) {
            runSafely(action)
            return
        }
        ensureRegistered()
        pending += Task(ticks, action)
    }

    private fun ensureRegistered() {
        if (registered) return
        synchronized(registerLock) {
            if (registered) return
            ClientTickEvents.END_CLIENT_TICK.register { _ -> tick() }
            registered = true
        }
    }

    internal fun tick() {
        if (pending.isEmpty()) return
        val due = mutableListOf<Task>()
        for (task in pending) {
            task.ticksLeft--
            if (task.ticksLeft <= 0 && pending.remove(task)) due += task
        }
        due.forEach { runSafely(it.action) }
    }

    private fun runSafely(action: () -> Unit) {
        runCatching(action).onFailure { Dsd.logger.error("[DSD] delayed task failed", it) }
    }
}

/** Local player identity, so `block/` and `autofill/` never import Minecraft types. */
object McLocalPlayer {
    val name: String?
        get() = Dsd.mc.player?.gameProfile?.name
}
