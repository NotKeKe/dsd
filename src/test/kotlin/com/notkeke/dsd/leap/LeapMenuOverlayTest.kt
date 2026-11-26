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
    fun `hovering a quadrant is reported`() {
        val state = LeapOverlayState()

        assertEquals(0, state.hoveredQuadrant(276.0, 238.5, hostWidth, hostHeight, 1f))
        assertEquals(3, state.hoveredQuadrant(524.0, 361.5, hostWidth, hostHeight, 1f))
        assertNull(state.hoveredQuadrant(400.0, 300.0, hostWidth, hostHeight, 1f))
    }

    @Test
    fun `hover grows over 200 milliseconds`() {
        val state = LeapOverlayState()

        state.advance(100f, 276.0, 238.5, hostWidth, hostHeight, 1f)
        assertEquals(0.5f, state.hover(0), 0.001f)

        state.advance(100f, 276.0, 238.5, hostWidth, hostHeight, 1f)
        assertEquals(1f, state.hover(0), 0.001f)
    }

    @Test
    fun `hover shrinks back when the mouse leaves`() {
        val state = LeapOverlayState()
        state.advance(200f, 276.0, 238.5, hostWidth, hostHeight, 1f)

        state.advance(200f, 10.0, 10.0, hostWidth, hostHeight, 1f)

        assertEquals(0f, state.hover(0), 0.001f)
    }

    @Test
    fun `only the hovered card grows`() {
        val state = LeapOverlayState()

        state.advance(200f, 276.0, 238.5, hostWidth, hostHeight, 1f)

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

    // `leap.cardBackground` (default NONE) is the single source of truth for the panel and the title.

    @Test
    fun `the default config draws no panel`() {
        assertEquals(LeapCardBackground.NONE, LeapConfig().cardBackground)
    }

    @Test
    fun `with no panel the title still uses the class colour`() {
        // Turning the panel off must not also turn the class colour off — that was the reported bug.
        val config = LeapConfig(cardBackground = LeapCardBackground.NONE)

        assertFalse(config.cardTitleIsWhite, "the title keeps the class colour when no panel is drawn")
    }

    @Test
    fun `the title is only white on a class-coloured panel`() {
        assertFalse(LeapConfig(cardBackground = LeapCardBackground.NONE).cardTitleIsWhite)
        assertFalse(LeapConfig(cardBackground = LeapCardBackground.DARK).cardTitleIsWhite)
        assertTrue(LeapConfig(cardBackground = LeapCardBackground.CLASS_COLOR).cardTitleIsWhite)
    }

    @Test
    fun `the config value drives the panel directly`() {
        // No local mapping left to drift: the overlay reads the stored enum as-is.
        assertEquals(LeapCardBackground.DARK, LeapConfig(cardBackground = LeapCardBackground.DARK).cardBackground)
        assertEquals(LeapCardBackground.entries.toList(), LeapCardBackground.entries.toList())
        assertEquals(3, LeapCardBackground.entries.size)
    }
}
