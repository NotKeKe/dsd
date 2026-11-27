package com.notkeke.dsd.leap

import com.notkeke.dsd.core.config.LeapCardBackground
import com.notkeke.dsd.core.config.LeapConfig
import com.notkeke.dsd.core.config.LeapKeybindMode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Overlay geometry, hover animation and hotkey mapping, from `docs/spec/leap.md` §3.
 *
 * All three are pure so they can be tested without a window: the Minecraft layer only translates the
 * rectangles into draw calls and feeds real mouse/key events in.
 */
class LeapMenuOverlayTest {

    private val hostWidth = 800
    private val hostHeight = 600

    // Four cards of 200x75, 24 units away from the centre lines, anchored at the inner corner.
    @Test
    fun `cards sit in their quadrant next to the vertical and horizontal centre lines`() {
        assertEquals(LeapRect(176f, 201f, 200f, 75f), LeapLayout.cardRect(0, hostWidth, hostHeight, 1f))
        assertEquals(LeapRect(424f, 201f, 200f, 75f), LeapLayout.cardRect(1, hostWidth, hostHeight, 1f))
        assertEquals(LeapRect(176f, 324f, 200f, 75f), LeapLayout.cardRect(2, hostWidth, hostHeight, 1f))
        assertEquals(LeapRect(424f, 324f, 200f, 75f), LeapLayout.cardRect(3, hostWidth, hostHeight, 1f))
    }

    @Test
    fun `hover growth expands the card symmetrically`() {
        assertEquals(LeapRect(166f, 191f, 210f, 85f), LeapLayout.cardRect(0, hostWidth, hostHeight, 1f, grow = 5f))
    }

    // Odin parity: the hovered card grows as a whole (panel, head, text) around the corner facing the
    // screen centre, so that corner stays put while the card pushes towards the world edge.
    @Test
    fun `hover scales the whole card around its inner corner`() {
        // 800x600, CARD 200x75, GAP 24: the inner corner of each quadrant.
        val innerCorners = listOf(376f to 276f, 424f to 276f, 376f to 324f, 424f to 324f)
        val grow = 5f

        innerCorners.forEachIndexed { quadrant, (anchorX, anchorY) ->
            val resting = LeapLayout.logicalRect(quadrant, hostWidth, hostHeight, grow = 0f)
            val grown = LeapLayout.logicalRect(quadrant, hostWidth, hostHeight, grow)
            val transform = LeapLayout.hoverTransform(quadrant, hostWidth, hostHeight, grow)

            assertEquals(anchorX, transform.anchorX, EPSILON, "anchor x of quadrant $quadrant")
            assertEquals(anchorY, transform.anchorY, EPSILON, "anchor y of quadrant $quadrant")

            // Scaling the resting rectangle about that anchor lands exactly on the grown rectangle.
            assertEquals(grown.x, transform.apply(resting.x, resting.y).x, EPSILON, "TL x of quadrant $quadrant")
            assertEquals(grown.y, transform.apply(resting.x, resting.y).y, EPSILON, "TL y of quadrant $quadrant")
            assertEquals(grown.right, transform.apply(resting.right, resting.y).x, EPSILON, "TR x of quadrant $quadrant")
            assertEquals(grown.y, transform.apply(resting.right, resting.y).y, EPSILON, "TR y of quadrant $quadrant")
            assertEquals(grown.x, transform.apply(resting.x, resting.bottom).x, EPSILON, "BL x of quadrant $quadrant")
            assertEquals(grown.bottom, transform.apply(resting.x, resting.bottom).y, EPSILON, "BL y of quadrant $quadrant")
            assertEquals(grown.right, transform.apply(resting.right, resting.bottom).x, EPSILON, "BR x of quadrant $quadrant")
            assertEquals(grown.bottom, transform.apply(resting.right, resting.bottom).y, EPSILON, "BR y of quadrant $quadrant")
        }

        // No hover means no scaling: the identity transform.
        val resting = LeapLayout.hoverTransform(0, hostWidth, hostHeight, 0f)
        assertEquals(1f, resting.scaleX, EPSILON)
        assertEquals(1f, resting.scaleY, EPSILON)
    }

    @Test
    fun `scale grows the layout around the screen centre`() {
        val scaled = LeapLayout.cardRect(0, hostWidth, hostHeight, 2f)

        assertEquals(-48f, scaled.x)
        assertEquals(400f, scaled.width)
        assertEquals(102f, scaled.y)
        assertEquals(150f, scaled.height)
    }

    @Test
    fun `hit testing uses the card rectangle`() {
        val card = LeapLayout.cardRect(0, hostWidth, hostHeight, 1f)

        assertTrue(card.contains(276.0, 238.5))
        assertFalse(card.contains(500.0, 238.5))
    }

    @Test
    fun `the whole screen quadrant is the hover target`() {
        val state = LeapOverlayState()

        assertEquals(0, state.quadrantAt(10.0, 10.0, hostWidth, hostHeight))
        assertEquals(1, state.quadrantAt(790.0, 10.0, hostWidth, hostHeight))
        assertEquals(2, state.quadrantAt(10.0, 590.0, hostWidth, hostHeight))
        assertEquals(3, state.quadrantAt(790.0, 590.0, hostWidth, hostHeight))

        // Odin's quadrants are half-open on the top/left, so the centre lines belong to right/bottom.
        assertEquals(3, state.quadrantAt(400.0, 300.0, hostWidth, hostHeight))
    }

    @Test
    fun `hovering anywhere in a quadrant grows its card`() {
        val state = LeapOverlayState()

        // (5,5) is far outside card 0's rectangle but still inside the top-left quadrant.
        state.advance(100f, 5.0, 5.0, hostWidth, hostHeight)

        assertEquals(0.5f, state.hover(0), 0.001f)
        assertEquals(0f, state.hover(1), 0.001f)
        assertEquals(0f, state.hover(2), 0.001f)
        assertEquals(0f, state.hover(3), 0.001f)
    }

    @Test
    fun `hover grows over 200 milliseconds`() {
        val state = LeapOverlayState()

        state.advance(100f, 276.0, 238.5, hostWidth, hostHeight)
        assertEquals(0.5f, state.hover(0), 0.001f)

        state.advance(100f, 276.0, 238.5, hostWidth, hostHeight)
        assertEquals(1f, state.hover(0), 0.001f)
    }

    @Test
    fun `hover shrinks back when the mouse moves to another quadrant`() {
        val state = LeapOverlayState()
        state.advance(200f, 276.0, 238.5, hostWidth, hostHeight)

        state.advance(200f, 790.0, 590.0, hostWidth, hostHeight)

        assertEquals(0f, state.hover(0), 0.001f)
    }

    @Test
    fun `only the hovered card grows`() {
        val state = LeapOverlayState()

        state.advance(200f, 276.0, 238.5, hostWidth, hostHeight)

        assertEquals(1f, state.hover(0), 0.001f)
        assertEquals(0f, state.hover(1), 0.001f)
        assertEquals(0f, state.hover(2), 0.001f)
        assertEquals(0f, state.hover(3), 0.001f)
    }

    @Test
    fun `CORNERS mode maps the number keys to quadrants`() {
        val slots = List(4) { DungeonPlayer("P$it", DungeonClass.MAGE, 30, false) }

        assertEquals(0, LeapKeymap.quadrantFor(LeapKeybindMode.CORNERS, '1'.code, slots))
        assertEquals(1, LeapKeymap.quadrantFor(LeapKeybindMode.CORNERS, '2'.code, slots))
        assertEquals(2, LeapKeymap.quadrantFor(LeapKeybindMode.CORNERS, '3'.code, slots))
        assertEquals(3, LeapKeymap.quadrantFor(LeapKeybindMode.CORNERS, '4'.code, slots))
        assertNull(LeapKeymap.quadrantFor(LeapKeybindMode.CORNERS, '5'.code, slots))
        assertNull(LeapKeymap.quadrantFor(LeapKeybindMode.CORNERS, 'q'.code, slots))
    }

    @Test
    fun `CLASS mode maps the number keys to the class slot`() {
        val slots = listOf(
            DungeonPlayer("Abe", DungeonClass.ARCHER, 30, false),
            DungeonPlayer("Dan", DungeonClass.MAGE, 30, false),
            DungeonPlayer("Eve", DungeonClass.HEALER, 30, false),
            DungeonPlayer("Cid", DungeonClass.TANK, 30, false),
        )

        assertEquals(0, LeapKeymap.quadrantFor(LeapKeybindMode.CLASS, '1'.code, slots))
        assertNull(LeapKeymap.quadrantFor(LeapKeybindMode.CLASS, '2'.code, slots))
        assertEquals(2, LeapKeymap.quadrantFor(LeapKeybindMode.CLASS, '3'.code, slots))
        assertEquals(1, LeapKeymap.quadrantFor(LeapKeybindMode.CLASS, '4'.code, slots))
        assertEquals(3, LeapKeymap.quadrantFor(LeapKeybindMode.CLASS, '5'.code, slots))
    }

    @Test
    fun `CLASS mode ignores keys that are not 1-5`() {
        val slots = listOf(DungeonPlayer("Abe", DungeonClass.ARCHER, 30, false))

        assertNull(LeapKeymap.quadrantFor(LeapKeybindMode.CLASS, '0'.code, slots))
        assertNull(LeapKeymap.quadrantFor(LeapKeybindMode.CLASS, '6'.code, slots))
    }

    // `docs/spec/leap.md` §3: while the custom menu replaces the screen, the digit keys 1-9 are
    // swallowed so the invisible container never gets a hotbar swap. Everything else passes through.
    @Test
    fun `the digit row 1 to 9 is swallowed as hotbar swap keys`() {
        for (key in 49..57) {
            assertTrue(LeapKeymap.isHotbarSwapKey(key), "key code $key must be swallowed")
        }

        assertFalse(LeapKeymap.isHotbarSwapKey(48))
        assertFalse(LeapKeymap.isHotbarSwapKey(58))
        assertFalse(LeapKeymap.isHotbarSwapKey(256))
        assertFalse(LeapKeymap.isHotbarSwapKey(81))
    }

    // `leap.cardBackground` (default NONE) is the single source of truth for the panel and the title.
    // The three-way painting rules are covered by `CardBackgroundTest`.

    @Test
    fun `the default config draws no panel`() {
        assertEquals(LeapCardBackground.NONE, LeapConfig().cardBackground)
    }

    @Test
    fun `the config value drives the panel directly`() {
        // No local mapping left to drift: the overlay reads the stored enum as-is.
        assertEquals(LeapCardBackground.DARK, LeapConfig(cardBackground = LeapCardBackground.DARK).cardBackground)
        assertEquals(3, LeapCardBackground.entries.size)
    }

    private companion object {
        /** Float tolerance for the geometry transform. */
        const val EPSILON = 1e-3f
    }
}
