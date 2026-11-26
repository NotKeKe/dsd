package com.notkeke.dsd.leap

import com.notkeke.dsd.core.config.LeapKeybindMode
import kotlin.math.abs
import kotlin.math.min

/**
 * A rectangle in screen (GUI) coordinates.
 *
 * `x`/`y` are the top-left corner; the leap overlay draws and hit-tests with the same values.
 */
data class LeapRect(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = x + width
    val bottom: Float get() = y + height

    fun contains(pointX: Double, pointY: Double): Boolean =
        pointX >= x && pointX <= right && pointY >= y && pointY <= bottom
}

/**
 * Card geometry of the leap overlay.
 *
 * Ported from Odin's `LeapMenu.LeapQuadrant`/`leapCard` (BSD-3-Clause) — see NOTICE. Odin anchors each
 * 200x75 card at the inner corner of its quadrant, 24 units from the centre lines; the whole layout is
 * scaled by `leap.scale`. Odin scales around the anchor corner, we scale around the screen centre,
 * which keeps the four cards symmetric at every scale.
 */
object LeapLayout {

    /** Card size in logical units (before `leap.scale`). */
    const val CARD_WIDTH: Float = 200f
    const val CARD_HEIGHT: Float = 75f

    /** Distance between a card's inner corner and the screen's centre lines. */
    const val CENTER_GAP: Float = 24f

    /** Extra size a fully hovered card gains on each side. */
    const val GROW: Float = 5f

    /** Time a card takes to reach full hover growth. */
    const val HOVER_MILLIS: Float = 200f

    /** Corner radius of the card background. */
    const val CORNER_RADIUS: Float = 9f

    const val QUADRANTS: Int = 4

    /**
     * Card rectangle in logical units, before `leap.scale` is applied.
     *
     * Quadrant 0 is top-left, 1 top-right, 2 bottom-left, 3 bottom-right.
     *
     * @param grow hover growth in units added on both sides (0 for the resting card).
     */
    fun logicalRect(quadrant: Int, hostWidth: Int, hostHeight: Int, grow: Float = 0f): LeapRect {
        val left = quadrant % 2 == 0
        val top = quadrant < 2
        val width = CARD_WIDTH + grow * 2f
        val height = CARD_HEIGHT + grow * 2f
        val innerX = if (left) hostWidth / 2f - CENTER_GAP else hostWidth / 2f + CENTER_GAP
        val innerY = if (top) hostHeight / 2f - CENTER_GAP else hostHeight / 2f + CENTER_GAP
        return LeapRect(
            x = if (left) innerX - width else innerX,
            y = if (top) innerY - height else innerY,
            width = width,
            height = height,
        )
    }

    /** The same rectangle after `leap.scale` is applied around the screen centre. */
    fun cardRect(
        quadrant: Int,
        hostWidth: Int,
        hostHeight: Int,
        scale: Float,
        grow: Float = 0f,
    ): LeapRect {
        val logical = logicalRect(quadrant, hostWidth, hostHeight, grow)
        val centerX = hostWidth / 2f
        val centerY = hostHeight / 2f
        return LeapRect(
            x = centerX + (logical.x - centerX) * scale,
            y = centerY + (logical.y - centerY) * scale,
            width = logical.width * scale,
            height = logical.height * scale,
        )
    }
}

/**
 * Whether a card gets a filled panel, and which colour family it uses.
 *
 * `docs/spec/leap.md` §3: `leap.drawBackground` (default `false`) keeps the panel off so only the head
 * and the text sit on top of the vanilla container screen; when it is on, `leap.colorStyle` picks the
 * class colour instead of the translucent dark grey.
 */
enum class LeapCardBackground {

    /** No panel at all — head and text only. */
    NONE,

    /** Translucent dark grey panel. */
    DARK,

    /** Translucent panel in the player's class colour. */
    CLASS_COLOR,
    ;

    /**
     * `true` when the panel is as bright as the class colour, so the title switches to white to stay
     * readable. Without a panel the title keeps the class colour.
     */
    val whiteTitle: Boolean
        get() = this == CLASS_COLOR

    companion object {
        fun of(drawBackground: Boolean, colorStyle: Boolean): LeapCardBackground = when {
            !drawBackground -> NONE
            colorStyle -> CLASS_COLOR
            else -> DARK
        }
    }
}

/**
 * Per-card hover animation progress (`0` resting … `1` fully grown).
 *
 * The overlay advances it once per rendered frame with the frame's delta; `docs/spec/leap.md` §3 asks
 * for roughly 5 units of growth over 200 ms, so the value is a plain linear ramp and the Minecraft
 * layer multiplies it by [LeapLayout.GROW].
 */
class LeapOverlayState(private val hoverMillis: Float = LeapLayout.HOVER_MILLIS) {

    private val hover = FloatArray(LeapLayout.QUADRANTS)

    /** Quadrant under the pointer, or `null` when the pointer is outside every card. */
    fun hoveredQuadrant(
        mouseX: Double,
        mouseY: Double,
        hostWidth: Int,
        hostHeight: Int,
        scale: Float,
    ): Int? = (0 until LeapLayout.QUADRANTS).firstOrNull { quadrant ->
        LeapLayout.cardRect(quadrant, hostWidth, hostHeight, scale).contains(mouseX, mouseY)
    }

    /** Moves every card's hover value towards its target by at most one full ramp per frame. */
    fun advance(
        deltaMillis: Float,
        mouseX: Double,
        mouseY: Double,
        hostWidth: Int,
        hostHeight: Int,
        scale: Float,
    ) {
        val hovered = hoveredQuadrant(mouseX, mouseY, hostWidth, hostHeight, scale)
        val step = if (hoverMillis <= 0f) 1f else (deltaMillis / hoverMillis).coerceIn(0f, 1f)
        for (quadrant in 0 until LeapLayout.QUADRANTS) {
            val target = if (quadrant == hovered) 1f else 0f
            val current = hover[quadrant]
            hover[quadrant] = when {
                abs(target - current) <= step -> target
                current < target -> current + step
                else -> current - step
            }
        }
    }

    /** Current hover progress of [quadrant], `0`-`1`. */
    fun hover(quadrant: Int): Float = hover[quadrant]

    fun reset() = hover.fill(0f)
}

/**
 * Maps the 1-5 hotkeys inside the leap menu to a card index.
 *
 * Ported from Odin's `LeapMenu.leapByKey` (BSD-3-Clause) — see NOTICE. `CORNERS` addresses quadrants
 * directly; `CLASS` addresses the card holding a given class, wherever the sorting put it.
 */
object LeapKeymap {

    /** `InputConstants.KEY_1`; the digits are contiguous, so `KEY_1 + n` gives the rest. */
    const val KEY_1: Int = 49

    fun quadrantFor(
        mode: LeapKeybindMode,
        keyCode: Int,
        slots: List<DungeonPlayer>,
    ): Int? {
        val index = keyCode - KEY_1
        return when (mode) {
            LeapKeybindMode.CORNERS ->
                index.takeIf { it in 0 until LeapLayout.QUADRANTS }

            LeapKeybindMode.CLASS -> {
                val clazz = DungeonClass.PLAYABLE.getOrNull(index) ?: return null
                slots.indexOfFirst { it.clazz == clazz }.takeIf { it >= 0 }
            }
        }
    }

    /** Largest key the overlay consumes, used by the Minecraft layer for its debug logging. */
    val MAX_KEY: Int = KEY_1 + DungeonClass.PLAYABLE.size - 1

    /** `true` when [keyCode] is a digit the overlay may consume. */
    fun isLeapKey(keyCode: Int): Boolean = keyCode in KEY_1..min(KEY_1 + 4, MAX_KEY)
}
