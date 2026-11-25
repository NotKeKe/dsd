package com.notkeke.dsd.mc

import com.notkeke.dsd.core.chat.ChatBus
import net.fabricmc.fabric.api.client.message.v1.ClientReceiveMessageEvents

/**
 * Bridges live Minecraft chat into the pure [ChatBus].
 *
 * This is the replacement for DSD's `latest.log` tailing loop: no files, no polling, no threads.
 */
object McChatListener {

    fun register(bus: ChatBus) {
        // Server/system messages ("Party Finder > …", "You have teleported to …").
        ClientReceiveMessageEvents.GAME.register { message, overlay ->
            if (!overlay) {
                bus.publish(message.string)
            }
        }

        // Player chat, which auto-fill triggers may also match.
        ClientReceiveMessageEvents.CHAT.register { message, _, _, _, _ ->
            bus.publish(message.string)
        }
    }
}
