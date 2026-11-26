package com.notkeke.dsd.mc

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.core.config.LeapCardBackground
import com.notkeke.dsd.core.config.LeapChannel
import com.notkeke.dsd.core.config.LeapConfig
import com.notkeke.dsd.core.util.Clock
import com.notkeke.dsd.leap.DungeonClass
import com.notkeke.dsd.leap.DungeonPlayer
import com.notkeke.dsd.leap.LeapAction
import com.notkeke.dsd.leap.LeapClickGate
import com.notkeke.dsd.leap.LeapClickPlanner
import com.notkeke.dsd.leap.LeapFeature
import com.notkeke.dsd.leap.LeapKeymap
import com.notkeke.dsd.leap.LeapLayout
import com.notkeke.dsd.leap.LeapMessages
import com.notkeke.dsd.leap.LeapOutput
import com.notkeke.dsd.leap.LeapOverlayState
import com.notkeke.dsd.leap.SlotName
import com.notkeke.dsd.leap.cardTitleIsWhite
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.PlayerFaceExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.world.inventory.ContainerInput
import java.util.Collections
import java.util.IdentityHashMap
import kotlin.math.sqrt

/**
 * Draws the four leap cards over the vanilla container screen and turns clicks/keys into leaps.
 *
 * Ported from Odin's `LeapMenu` (BSD-3-Clause) — see NOTICE. Odin renders through its own Compose
 * runner; this draws directly with [GuiGraphicsExtractor] on top of the screen Fabric already opened,
 * which is why the whole UI framework is not ported.
 *
 * Everything decided here is delegated: ordering, card geometry, hover easing, click mapping and the
 * message text all live in `com.notkeke.dsd.leap`. This class only translates game events and draw
 * calls, and it never lets an exception escape an event handler.
 *
 * Wiring: `DsdMod` calls [register] once, after `LeapFeature.init`.
 */
object McLeapOverlay {

    private const val TITLE_SPIRIT_LEAP = "Spirit Leap"
    private const val TITLE_TELEPORT = "Teleport to Player"

    /** `menu.slots[11..15]` hold the four teammates in Hypixel's Spirit Leap menu. */
    private const val LEAP_SLOT_FROM = 11
    private const val LEAP_SLOT_COUNT = 5

    /** Tab-list refreshes are throttled to this many client ticks (no player-info event without a mixin). */
    private const val TICK_REFRESH_INTERVAL = 10

    private const val MILLIS_PER_FRAME = 50f
    private const val MIN_SCALE = 0.5f
    private const val MAX_SCALE = 2f
    private const val FACE_RATIO = 0.76f
    private const val BACKGROUND_ALPHA = 0xBF
    private const val WHITE = 0xFFFFFF
    private const val MINECRAFT_RED = 0xFF5555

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
            ScreenEvents.afterForeground(container).register { s, graphics, mouseX, mouseY, delta ->
                onForeground(s, graphics, mouseX, mouseY, delta)
            }
            ScreenMouseEvents.allowMouseClick(container).register { s, event -> onMouseClick(s, event) }
            ScreenKeyboardEvents.allowKeyPress(container).register { s, event -> onKeyPress(s, event) }

            refreshTeammates()
            overlayState.reset()
        }.onFailure { error -> Dsd.logger.warn("[DSD] leap overlay could not attach", error) }
    }

    private fun isLeapScreen(screen: AbstractContainerScreen<*>): Boolean {
        val title = runCatching { screen.title.string }.getOrNull() ?: return false
        return title == TITLE_SPIRIT_LEAP || title == TITLE_TELEPORT
    }

    // ---------------------------------------------------------------- rendering

    private fun onForeground(
        screen: Screen,
        graphics: GuiGraphicsExtractor,
        mouseX: Int,
        mouseY: Int,
        delta: Float,
    ) {
        runCatching {
            val container = screen as? AbstractContainerScreen<*> ?: return
            if (!LeapFeature.isActive) return

            val slots = LeapFeature.slots()
            if (slots.all { it.isEmpty }) return

            val settings = LeapFeature.settings()
            val scale = scaleOf(settings)
            val width = container.width
            val height = container.height
            overlayState.advance(
                delta * MILLIS_PER_FRAME,
                mouseX.toDouble(),
                mouseY.toDouble(),
                width,
                height,
                scale,
            )

            val pose = graphics.pose()
            val centerX = width / 2f
            val centerY = height / 2f
            pose.pushMatrix()
            try {
                pose.translate(centerX, centerY)
                pose.scale(scale, scale)
                pose.translate(-centerX, -centerY)
                for (quadrant in 0 until LeapLayout.QUADRANTS) {
                    val player = slots[quadrant]
                    if (player.isEmpty) continue
                    drawCard(graphics, player, quadrant, width, height, settings, overlayState.hover(quadrant))
                }
            } finally {
                pose.popMatrix()
            }
        }.onFailure { error -> Dsd.logger.warn("[DSD] leap overlay render failed", error) }
    }

    private fun drawCard(
        graphics: GuiGraphicsExtractor,
        player: DungeonPlayer,
        quadrant: Int,
        hostWidth: Int,
        hostHeight: Int,
        settings: LeapConfig,
        hover: Float,
    ) {
        val rect = LeapLayout.logicalRect(quadrant, hostWidth, hostHeight, grow = hover * LeapLayout.GROW)
        val background = settings.cardBackground
        if (background != LeapCardBackground.NONE) {
            val panelRgb = if (background == LeapCardBackground.CLASS_COLOR) {
                classRgb(player.clazz)
            } else {
                DEFAULT_BACKGROUND_RGB
            }
            roundedRect(
                graphics,
                rect.x,
                rect.y,
                rect.width,
                rect.height,
                LeapLayout.CORNER_RADIUS,
                withAlpha(panelRgb, BACKGROUND_ALPHA),
            )
        }

        val face = (LeapLayout.CARD_HEIGHT * FACE_RATIO).toInt()
        val faceX = (rect.x + 9f).toInt()
        val faceY = (rect.y + 9f).toInt()
        runCatching { McTabList.skinOf(player.name)?.let { skin -> PlayerFaceExtractor.extractRenderState(graphics, skin, faceX, faceY, face) } }

        val font = Dsd.mc.font
        val textX = (rect.x + 15f + face).toInt()
        val title = if (settings.onlyClass) player.clazz.name else player.name
        val titleColor = if (settings.cardTitleIsWhite) opaque(WHITE) else opaque(classRgb(player.clazz))
        graphics.text(font, title, textX, (rect.y + rect.height / 2.5f).toInt(), titleColor, TEXT_WITH_SHADOW)

        if (!settings.onlyClass || player.isDead) {
            val subtitle = if (player.isDead) "DEAD" else player.clazz.name.lowercase()
            val subtitleColor = if (player.isDead) opaque(MINECRAFT_RED) else opaque(WHITE)
            graphics.text(font, subtitle, textX, (rect.y + rect.height / 1.7f).toInt(), subtitleColor, TEXT_WITH_SHADOW)
        }
    }

    /** Filled rectangle with approximated rounded corners (Fabric path: no custom shader). */
    private fun roundedRect(
        graphics: GuiGraphicsExtractor,
        x: Float,
        y: Float,
        width: Float,
        height: Float,
        radius: Float,
        color: Int,
    ) {
        val r = radius.coerceAtMost(minOf(width, height) / 2f)
        val left = x.toInt()
        val top = y.toInt()
        val right = (x + width).toInt()
        val bottom = (y + height).toInt()
        val rows = r.toInt()

        for (row in 0 until rows) {
            val dy = r - row - 0.5f
            val inset = (r - sqrt((r * r - dy * dy).coerceAtLeast(0f))).toInt()
            graphics.fill(left + inset, top + row, right - inset, top + row + 1, color)
            graphics.fill(left + inset, bottom - row - 1, right - inset, bottom - row, color)
        }
        graphics.fill(left, top + rows, right, bottom - rows, color)
    }

    // ---------------------------------------------------------------- input

    private fun onMouseClick(screen: Screen, event: MouseButtonEvent): Boolean =
        runCatching {
            val container = screen as? AbstractContainerScreen<*> ?: return true
            if (event.button() != LEFT_BUTTON) return true

            val quadrant = hoveredQuadrant(container, event.x(), event.y()) ?: return true
            val player = LeapFeature.slots().getOrNull(quadrant) ?: return true
            if (player.isEmpty) return false

            activate(container, player)
            false
        }.getOrElse { error ->
            Dsd.logger.warn("[DSD] leap click failed", error)
            true
        }

    private fun onKeyPress(screen: Screen, event: KeyEvent): Boolean =
        runCatching {
            val container = screen as? AbstractContainerScreen<*> ?: return true
            val settings = LeapFeature.settings()
            val quadrant = LeapKeymap.quadrantFor(settings.keybindMode, event.key(), LeapFeature.slots())
                ?: return true
            val player = LeapFeature.slots().getOrNull(quadrant) ?: return true
            if (player.isEmpty) return true

            activate(container, player)
            false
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

    private fun classRgb(clazz: DungeonClass): Int = when (clazz) {
        DungeonClass.ARCHER -> 0xFFAA00
        DungeonClass.BERSERK -> 0xAA0000
        DungeonClass.HEALER -> 0xFF55FF
        DungeonClass.MAGE -> 0x55FFFF
        DungeonClass.TANK -> 0x00AA00
        DungeonClass.EMPTY -> WHITE
    }

    private fun withAlpha(rgb: Int, alpha: Int): Int = (((alpha and 0xFF) shl 24) or (rgb and 0xFFFFFF))

    private fun opaque(rgb: Int): Int = withAlpha(rgb, 0xFF)

    private const val DEFAULT_BACKGROUND_RGB = 0x383838
    private const val LEFT_BUTTON = 0

    /** Text is always drawn with its drop shadow so it stays readable without a panel. */
    private const val TEXT_WITH_SHADOW = true
}
