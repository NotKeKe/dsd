package com.notkeke.dsd.mc

import net.minecraft.network.chat.ClickEvent

/**
 * A client-owned click action: vanilla renders it as clickable, while [McChatClicks] intercepts the
 * mouse click before the vanilla handler and runs the registered callback.
 */
data class ClientClickEvent(val id: String) : ClickEvent {
    override fun action(): ClickEvent.Action = ClickEvent.Action.CUSTOM
}
