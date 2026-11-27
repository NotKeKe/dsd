package com.notkeke.dsd.mc

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.core.config.LeapChannel
import com.notkeke.dsd.core.config.LeapConfig
import com.notkeke.dsd.core.util.Clock
import com.notkeke.dsd.leap.DungeonPlayer
import com.notkeke.dsd.leap.LeapAction
import com.notkeke.dsd.leap.LeapClickGate
import com.notkeke.dsd.leap.LeapClickPlanner
import com.notkeke.dsd.leap.LeapFeature
import com.notkeke.dsd.leap.LeapKeymap
import com.notkeke.dsd.leap.LeapMenuGate
import com.notkeke.dsd.leap.LeapMessages
import com.notkeke.dsd.leap.LeapOutput
import com.notkeke.dsd.leap.LeapOverlayState
import com.notkeke.dsd.leap.SlotName
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.world.inventory.ContainerInput
import java.util.Collections
import java.util.IdentityHashMap

/**
 * Replaces the vanilla Spirit Leap / Teleport to Player screen with the four leap cards and turns
 * clicks/keys into leaps.
 *
 * Ported from Odin's `LeapMenu` (BSD-3-Clause) — see NOTICE. Odin renders through its own Compose
 * runner; this draws directly with [GuiGraphicsExtractor] from the screen render hook and cancels the
 * vanilla screen render, which is why the whole UI framework is not ported.
 *
 * Everything decided here is delegated: the takeover gate, ordering, card geometry, hover easing,
 * click mapping and the message text all live in `com.notkeke.dsd.leap`. This class only translates
 * game events and draw calls, and it never lets an exception escape an event handler.
 *
 * Wiring: `DsdMod` calls [register] once, after `LeapFeature.init`. Rendering is driven by the one
 * approved mixin (`mc/mixin/LeapMenuScreenMixin`), which asks [drawReplacement] and cancels the
 * vanilla render when it returns `true`.
 */
object McLeapOverlay {

    /** `menu.slots[11..15]` hold the four teammates in Hypixel's Spirit Leap menu. */
    private const val LEAP_SLOT_FROM = 11
    private const val LEAP_SLOT_COUNT = 5

    /** Tab-list refreshes are throttled to this many client ticks (no player-info event without a mixin). */
    private const val TICK_REFRESH_INTERVAL = 10

    private const val MILLIS_PER_FRAME = 50f
    private const val MIN_SCALE = 0.5f
    private const val MAX_SCALE = 2f

    private val overlayState = LeapOverlayState()
    private val gate = LeapClickGate(Clock.SYSTEM)
    private val instrumented: MutableSet<Screen> =
        Collections.newSetFromMap(IdentityHashMap())

    private var ticks = 0
    private var registered = false

    /** `/pc <message>` for [LeapChannel.PARTY], plain chat for [LeapChannel.CHAT]. */
    private val output = LeapOutput { channel, message ->
        when (channel) {
            LeapChannel.PARTY -> McChat.sendCommand("pc $message")
            LeapChannel.CHAT -> McChat.sendChat(message)
        }
    }

    fun register() {
        if (registered) return
        registered = true

        LeapFeature.installOutput(output)

        ScreenEvents.AFTER_INIT.register { _, screen, _, _ -> onScreenInit(screen) }
        ClientTickEvents.END_CLIENT_TICK.register { onTick() }
        ClientPlayConnectionEvents.JOIN.register { _, _, _ -> refreshTeammates() }
        ClientPlayConnectionEvents.DISCONNECT.register { _, _ -> LeapFeature.onWorldUnload() }
    }

    // ---------------------------------------------------------------- state

    private fun onTick() {
        if (!LeapFeature.isActive) return
        ticks++
        if (ticks % TICK_REFRESH_INTERVAL == 0) refreshTeammates()
    }

    /**
     * Re-reads the tab list.
     *
     * Fabric has no player-info event without a mixin, so the tick loop polls: the snapshot stays at
     * most half a second old, and it is always renewed when a leap screen opens.
     */
    private fun refreshTeammates() {
        runCatching {
            val local = McTabList.localName()
            if (local == null) {
                LeapFeature.updateTeammates(emptyList())
            } else {
                LeapFeature.updateTeammates(McTabList.displayNames(), local)
            }
        }.onFailure { error -> Dsd.logger.warn("[DSD] leap teammate refresh failed", error) }
    }

    // ---------------------------------------------------------------- screen hook-up

    private fun onScreenInit(screen: Screen) {
        runCatching {
            val container = screen as? AbstractContainerScreen<*> ?: return
            if (!isLeapScreen(container)) return
            if (!instrumented.add(container)) return

            ScreenEvents.remove(container).register { _ -> instrumented.remove(container) }
            ScreenMouseEvents.allowMouseClick(container).register { s, event -> onMouseClick(s, event) }
            ScreenMouseEvents.allowMouseRelease(container).register { s, _ -> swallowPointer(s) }
            ScreenMouseEvents.allowMouseDrag(container).register { s, _, _, _ -> swallowPointer(s) }
            ScreenMouseEvents.allowMouseScroll(container).register { s, _, _, _, _ -> swallowPointer(s) }
            ScreenKeyboardEvents.allowKeyPress(container).register { s, event -> onKeyPress(s, event) }

            refreshTeammates()
            overlayState.reset()
        }.onFailure { error -> Dsd.logger.warn("[DSD] leap overlay could not attach", error) }
    }

    private fun isLeapScreen(screen: AbstractContainerScreen<*>): Boolean =
        LeapMenuGate.isLeapTitle(titleOf(screen))

    /**
     * The takeover gate in one place: `null` unless [screen] is a leap screen the custom menu
     * replaces, otherwise the container and the sorted card slots the decision was made on.
     *
     * Gated by the pure [LeapMenuGate.takesOver]: the `leap.enabled` switch is on, the leap feature is
     * initialised, the title is supported and at least one card holds a player. With the switch off
     * or no teammates the vanilla screen is shown unchanged.
     */
    private fun takeoverScreen(screen: Screen): Pair<AbstractContainerScreen<*>, List<DungeonPlayer>>? {
        val container = screen as? AbstractContainerScreen<*> ?: return null
        if (!LeapFeature.isActive) return null
        val title = titleOf(container) ?: return null
        if (!LeapMenuGate.isLeapTitle(title)) return null
        val settings = LeapFeature.settings()
        // Cheap short-circuit: the switch is off, so do not sort the roster at all. takesOver() re-checks
        // the same value, so the pure gate stays the single source of truth.
        if (!settings.enabled) return null
        val slots = LeapFeature.slots()
        if (!LeapMenuGate.takesOver(title, slots, settings.enabled)) return null
        return container to slots
    }

    /**
     * `true` while the custom menu replaces [screen]; the gate itself is [takeoverScreen].
     *
     * Deliberate trade-off: rendering and input share this gate but not a failure state. If drawing
     * throws, [drawReplacement] returns `false` and the vanilla screen keeps rendering, while input
     * stays consumed because the takeover still holds here — a few unresponsive clicks are better
     * than a click reaching the invisible container. The failure is recorded by
     * [Dsd.logger.warn]; no mutable "render failed" flag is shared between the two paths.
     */
    private fun isReplacing(screen: Screen): Boolean = takeoverScreen(screen) != null

    private fun titleOf(screen: AbstractContainerScreen<*>): String? =
        runCatching { screen.title.string }.getOrNull()

    // ---------------------------------------------------------------- rendering

    /**
     * Draws the four cards in place of the vanilla leap screen.
     *
     * Called from the one approved mixin (`mc/mixin/LeapMenuScreenMixin`) at the head of the screen
     * render; returning `true` tells the mixin to cancel the vanilla render, so the container, its
     * title and the dim/blur background are never drawn. Everything is gated by the pure
     * [LeapMenuGate.takesOver]; returning `false` leaves the vanilla screen visible.
     *
     * No exception may escape this entry point (`AGENTS.md` §2.5/§2.6): on failure the error is logged
     * and the vanilla screen keeps drawing.
     */
    fun drawReplacement(
        screen: Screen,
        graphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        partialTick: Float,
    ): Boolean {
        return runCatching {
            val (container, slots) = takeoverScreen(screen) ?: return false

            val settings = LeapFeature.settings()
            val scale = scaleOf(settings)
            val width = container.width
            val height = container.height
            overlayState.advance(
                partialTick * MILLIS_PER_FRAME,
                mouseX.toDouble(),
                mouseY.toDouble(),
                width,
                height,
                scale,
            )

            McLeapCardRenderer.drawAll(
                graphics,
                slots,
                overlayState::hover,
                settings,
                width,
                height,
                scale,
            )
            true
        }.getOrElse { error ->
            Dsd.logger.warn("[DSD] leap menu render failed", error)
            false
        }
    }

    // ---------------------------------------------------------------- input

    private fun onMouseClick(screen: Screen, event: MouseButtonEvent): Boolean =
        runCatching {
            val container = screen as? AbstractContainerScreen<*> ?: return true
            if (!isReplacing(container)) return true

            // Every button is consumed while the menu replaces the screen; only a left click on a
            // non-empty card does something.
            if (event.button() == LEFT_BUTTON) {
                hoveredQuadrant(container, event.x(), event.y())?.let { quadrant ->
                    LeapFeature.slots()
                        .getOrNull(quadrant)
                        ?.takeUnless { it.isEmpty }
                        ?.let { player -> activate(container, player) }
                }
            }
            false
        }.getOrElse { error ->
            Dsd.logger.warn("[DSD] leap click failed", error)
            true
        }

    /** Release/drag/scroll are swallowed while the menu replaces the screen. */
    private fun swallowPointer(screen: Screen): Boolean =
        runCatching {
            val container = screen as? AbstractContainerScreen<*> ?: return true
            !isReplacing(container)
        }.getOrElse { error ->
            Dsd.logger.warn("[DSD] leap pointer event failed", error)
            true
        }

    private fun onKeyPress(screen: Screen, event: KeyEvent): Boolean =
        runCatching {
            val container = screen as? AbstractContainerScreen<*> ?: return true
            if (!isReplacing(container)) return true

            val settings = LeapFeature.settings()
            val slots = LeapFeature.slots()
            val quadrant = LeapKeymap.quadrantFor(settings.keybindMode, event.key(), slots)
            if (quadrant != null) {
                val player = slots.getOrNull(quadrant)
                if (player != null && !player.isEmpty) {
                    // A dead player is still consumed: activate() prints the dead notice.
                    activate(container, player)
                    return false
                }
            }

            // The invisible container must never see a hotbar swap (1-9), a drop, an offhand swap (F)
            // or a creative pick-item, so those keys are swallowed too.
            if (LeapKeymap.isHotbarSwapKey(event.key())) return false
            if (Dsd.mc.options.keyDrop.matches(event)) return false
            if (Dsd.mc.options.keySwapOffhand.matches(event)) return false
            if (Dsd.mc.options.keyPickItem.matches(event)) return false

            // Everything else (Esc, E, …) passes through so the screen can still be closed.
            true
        }.getOrElse { error ->
            Dsd.logger.warn("[DSD] leap hotkey failed", error)
            true
        }

    private fun hoveredQuadrant(screen: AbstractContainerScreen<*>, mouseX: Double, mouseY: Double): Int? =
        overlayState.hoveredQuadrant(
            mouseX,
            mouseY,
            screen.width,
            screen.height,
            scaleOf(LeapFeature.settings()),
        )

    /** Shared click/hotkey behaviour: dead notice, or the real slot click plus the configured message. */
    private fun activate(screen: AbstractContainerScreen<*>, player: DungeonPlayer) {
        val settings = LeapFeature.settings()
        val action = LeapClickPlanner.plan(
            player,
            slotNames(screen),
            settings.template,
            settings.sendOnClick,
        )
        when (action) {
            LeapAction.Dead -> McChat.line(LeapMessages.deadPlayer())
            LeapAction.Ignore -> Dsd.logger.debug("[DSD] leap: no container slot for {}", player.name)
            is LeapAction.Leap -> {
                if (!gate.allow(player.name)) return
                clickSlot(screen, action.slotIndex)
                action.message?.let { message -> output.send(settings.channel, message) }
            }
        }
    }

    private fun clickSlot(screen: AbstractContainerScreen<*>, slotIndex: Int) {
        val player = Dsd.mc.player ?: return
        val interactionManager = Dsd.mc.gameMode ?: return
        interactionManager.handleContainerInput(
            screen.menu.containerId,
            slotIndex,
            0,
            ContainerInput.PICKUP,
            player,
        )
    }

    /** The five teammate slots as name/index pairs for the pure matcher. */
    private fun slotNames(screen: AbstractContainerScreen<*>): List<SlotName> {
        val slots = screen.menu.slots
        val end = minOf(LEAP_SLOT_FROM + LEAP_SLOT_COUNT, slots.size)
        return (LEAP_SLOT_FROM until end).mapNotNull { index ->
            val slot = slots[index]
            if (!slot.hasItem()) null else SlotName(slot.index, slot.item.hoverName.string)
        }
    }

    private fun scaleOf(settings: LeapConfig): Float = settings.scale.coerceIn(MIN_SCALE, MAX_SCALE)

    private const val LEFT_BUTTON = 0
}
