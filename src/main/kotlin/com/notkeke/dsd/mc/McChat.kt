package com.notkeke.dsd.mc

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.core.text.RichText

/**
 * Outgoing chat: client-side messages and commands.
 *
 * Commands go through the connection (not simulated keystrokes) so they still send while a GUI is
 * open, which is exactly when auto-fill and the leap menu fire.
 */
object McChat {

    fun line(text: RichText) {
        lines(listOf(text))
    }

    fun lines(texts: List<RichText>) {
        if (texts.isEmpty()) return
        val client = Dsd.mc
        client.execute {
            texts.forEach { text ->
                client.gui.hud.chat.addClientSystemMessage(McTextAdapter.toComponent(text))
            }
        }
    }

    fun sendCommand(command: String) {
        val player = Dsd.mc.player ?: return
        player.connection.sendCommand(command.removePrefix("/"))
    }

    fun sendChat(message: String) {
        val player = Dsd.mc.player ?: return
        player.connection.sendChat(message)
    }
}
