package com.notkeke.dsd.leap

import com.notkeke.dsd.core.config.LeapKeybindMode
import kotlin.math.abs

/**
 * A rectangle in screen (GUI) coordinates.
 *
 * `x`/`y` are the top-left corner. Geometry reference only: the renderer composes the resting card
 * with [LeapHoverTransform], and clicks are resolved by the screen quadrant, not by this rectangle.
 */
data class LeapRect(
    val x: Float,
    val y: Float,
    val width: Float,
    val height: Float,
) {
    val right: Float get() = x + width
    val bottom: Float get() = y + height

    /** Test/reference only — the renderer now draws the resting rect through the hover pose. */
    fun contains(pointX: Double, pointY: Double): Boolean =
        pointX >= x && pointX <= right && pointY >= y && pointY <= bottom
}

/** A point in screen (GUI) coordinates. */
data class LeapPoint(val x: Float, val y: Float)

/**
 * The scaling a hovered card applies to its whole coordinate system.
 *
 * Odin parity: the hover growth is not a redraw with a bigger rectangle — panel, head and text are
 * drawn in the resting card's coordinates and then scaled as one, so everything grows together. The
 * anchor is the card's inner corner (the one facing the screen centre), which stays put while the
 * card pushes outwards towards the world edge.
 *
 * @property scaleX horizontal factor, `1` at rest.
 * @property scaleY vertical factor, `1` at rest.
 */
data class LeapHoverTransform(
    val anchorX: Float,
    val anchorY: Float,
    val scaleX: Float,
    val scaleY: Float,
) {
    /**
     * Maps a point of the resting card into the grown card.
     *
     * Test/reference only — the renderer composes the pose directly instead of mapping points.
     */
    fun apply(x: Float, y: Float): LeapPoint = LeapPoint(
        anchorX + (x - anchorX) * scaleX,
        anchorY + (y - anchorY) * scaleY,
    )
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

    /** `true` for the two left-hand quadrants; their card body grows leftwards from the inner corner. */
    private fun isLeft(quadrant: Int): Boolean = quadrant % 2 == 0

    /** `true` for the two upper quadrants; their card body grows upwards from the inner corner. */
    private fun isTop(quadrant: Int): Boolean = quadrant < 2

    /** Screen x of a card's inner (centre-facing) corner; the single source of the [CENTER_GAP] offset. */
    private fun innerX(quadrant: Int, hostWidth: Int): Float =
        if (isLeft(quadrant)) hostWidth / 2f - CENTER_GAP else hostWidth / 2f + CENTER_GAP

    /** Screen y of a card's inner (centre-facing) corner; the single source of the [CENTER_GAP] offset. */
    private fun innerY(quadrant: Int, hostHeight: Int): Float =
        if (isTop(quadrant)) hostHeight / 2f - CENTER_GAP else hostHeight / 2f + CENTER_GAP

    /**
     * Card rectangle in logical units, before `leap.scale` is applied.
     *
     * Quadrant 0 is top-left, 1 top-right, 2 bottom-left, 3 bottom-right.
     *
     * @param grow hover growth in units added on both sides (0 for the resting card).
     */
    fun logicalRect(quadrant: Int, hostWidth: Int, hostHeight: Int, grow: Float = 0f): LeapRect {
        val left = isLeft(quadrant)
        val top = isTop(quadrant)
        val width = CARD_WIDTH + grow * 2f
        val height = CARD_HEIGHT + grow * 2f
        val anchorX = innerX(quadrant, hostWidth)
        val anchorY = innerY(quadrant, hostHeight)
        return LeapRect(
            x = if (left) anchorX - width else anchorX,
            y = if (top) anchorY - height else anchorY,
            width = width,
            height = height,
        )
    }

    /**
     * The same rectangle after `leap.scale` is applied around the screen centre.
     *
     * Test/reference only — the renderer now draws the resting rect through the hover pose, so no
     * production code reads `cardRect` any more.
     */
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

    /**
     * The card corner nearest the screen centre (`docs/spec/leap.md` §3).
     *
     * The card is anchored at this corner, [CENTER_GAP] away from the centre lines on both axes, so
     * it never moves when the card grows.
     */
    fun innerCorner(quadrant: Int, hostWidth: Int, hostHeight: Int): LeapPoint =
        LeapPoint(innerX(quadrant, hostWidth), innerY(quadrant, hostHeight))

    /**
     * Hover scaling of [quadrant]'s card, anchored at its [innerCorner].
     *
     * Odin parity: the hover grows the card's whole coordinate system — panel, head and text are
     * drawn in the resting card's coordinates and scaled together — around the inner corner, so that
     * corner stays put and the card only grows outwards towards the world edge. [grow] is in logical
     * units per side, so `grow = 0` is the identity transform.
     */
    fun hoverTransform(
        quadrant: Int,
        hostWidth: Int,
        hostHeight: Int,
        grow: Float,
    ): LeapHoverTransform {
        val anchor = innerCorner(quadrant, hostWidth, hostHeight)
        return LeapHoverTransform(
            anchorX = anchor.x,
            anchorY = anchor.y,
            scaleX = (CARD_WIDTH + 2f * grow) / CARD_WIDTH,
            scaleY = (CARD_HEIGHT + 2f * grow) / CARD_HEIGHT,
        )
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

    /**
     * Quadrant under the pointer, `0`-`3` (`0` top-left, `1` top-right, `2` bottom-left,
     * `3` bottom-right).
     *
     * Odin parity: the hover target is the whole screen quadrant, not the card rectangle, so a card
     * starts growing as soon as the pointer reaches its corner of the screen. The split is half-open
     * on the top/left, so the centre lines themselves belong to the right/bottom quadrant.
     */
    fun quadrantAt(mouseX: Double, mouseY: Double, hostWidth: Int, hostHeight: Int): Int {
        val left = mouseX < hostWidth / 2.0
        val top = mouseY < hostHeight / 2.0
        return (if (top) 0 else 2) + (if (left) 0 else 1)
    }

    /** Moves every card's hover value towards its target by at most one full ramp per frame. */
    fun advance(
        deltaMillis: Float,
        mouseX: Double,
        mouseY: Double,
        hostWidth: Int,
        hostHeight: Int,
    ) {
        val hovered = quadrantAt(mouseX, mouseY, hostWidth, hostHeight)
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

    /**
     * `true` for the digit row 1-9, which the overlay swallows so the invisible container behind it
     * never sees a hotbar swap while the custom menu is replacing the screen.
     */
    fun isHotbarSwapKey(keyCode: Int): Boolean = keyCode in KEY_1..KEY_1 + 8
}
