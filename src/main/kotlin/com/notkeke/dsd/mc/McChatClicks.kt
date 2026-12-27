package com.notkeke.dsd.mc

import com.notkeke.dsd.Dsd
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.minecraft.client.gui.ActiveTextCollector
import net.minecraft.client.gui.components.ChatComponent
import net.minecraft.client.gui.screens.ChatScreen
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.ClickEvent
import java.util.concurrent.ConcurrentHashMap

/**
 * Client-side click callbacks for [com.notkeke.dsd.core.text.ClickAction.ClientAction] spans.
 *
 * Vanilla chat click handling only understands its own click events and runs a single command. The
 * manual-kick notice needs two steps on click (party kick line, then a delayed kick), so a
 * clickable span carries a [ClientClickEvent] instead. A Fabric screen mouse hook recognizes a left
 * click on that span, cancels vanilla handling, and runs the armed callback once.
 */
object McChatClicks {

    private val actions = ConcurrentHashMap<String, () -> Unit>()
    private var registered = false

    fun register() {
        if (registered) return
        registered = true
        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            if (screen !is ChatScreen) return@register
            ScreenMouseEvents.allowMouseClick(screen).register { s, event ->
                runCatching { handleClick(s, event) }
                    .onFailure { error -> Dsd.logger.warn("[DSD] chat click handling failed", error) }
                    .getOrDefault(true)
            }
        }
    }

    /** Arms [action] for a [ClientClickEvent] with [id]; clicking that span consumes the action. */
    fun arm(id: String, action: () -> Unit) {
        register()
        actions[id] = action
    }

    private fun handleClick(screen: Screen, event: MouseButtonEvent): Boolean {
        if (event.button() != 0 || Dsd.mc.hasShiftDown()) return true
        val chatScreen = screen as? ChatScreen ?: return true
        val click = clickedClickEvent(chatScreen, event) ?: return true
        if (click !is ClientClickEvent) return true
        val action = actions.remove(click.id)
        if (action != null) {
            runCatching { action() }
                .onFailure { error -> Dsd.logger.warn("[DSD] chat click action failed", error) }
        }
        return false
    }

    /** Mirrors how [ChatScreen] finds the clickable style under the mouse. */
    private fun clickedClickEvent(screen: ChatScreen, event: MouseButtonEvent): ClickEvent? {
        val finder = ActiveTextCollector.ClickableStyleFinder(screen.font, event.x().toInt(), event.y().toInt())
        val client = Dsd.mc
        client.gui.hud.chat.captureClickableText(
            finder,
            client.window.guiScaledHeight,
            client.gui.hud.guiTicks,
            ChatComponent.DisplayMode.FOREGROUND,
        )
        return finder.result()?.clickEvent
    }
}
