package com.notkeke.dsd.leap

import com.notkeke.dsd.core.config.LeapCardBackground
import com.notkeke.dsd.core.config.LeapConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * Card painting rules from `docs/spec/leap.md` §3.
 *
 * These live in `leap/` (not `mc/`) precisely so the three-way decision is covered: the reported bug was
 * that turning the panel off also turned the class colour off.
 */
class CardBackgroundTest {

    @Test
    fun `NONE draws no panel at all`() {
        DungeonClass.entries.forEach { clazz ->
            assertNull(panelRgb(LeapCardBackground.NONE, clazz), "no panel for $clazz")
        }
    }

    @Test
    fun `DARK draws the translucent grey regardless of class`() {
        DungeonClass.entries.forEach { clazz ->
            assertEquals(DARK_PANEL_RGB, panelRgb(LeapCardBackground.DARK, clazz))
        }
        assertEquals(0x383838, DARK_PANEL_RGB)
    }

    @Test
    fun `CLASS_COLOR draws the class colour`() {
        assertEquals(0xFFAA00, panelRgb(LeapCardBackground.CLASS_COLOR, DungeonClass.ARCHER))
        assertEquals(0xAA0000, panelRgb(LeapCardBackground.CLASS_COLOR, DungeonClass.BERSERK))
        assertEquals(0xFF55FF, panelRgb(LeapCardBackground.CLASS_COLOR, DungeonClass.HEALER))
        assertEquals(0x55FFFF, panelRgb(LeapCardBackground.CLASS_COLOR, DungeonClass.MAGE))
        assertEquals(0x00AA00, panelRgb(LeapCardBackground.CLASS_COLOR, DungeonClass.TANK))
        assertEquals(0xFFFFFF, panelRgb(LeapCardBackground.CLASS_COLOR, DungeonClass.EMPTY))
    }

    @Test
    fun `class colours match the legacy chat codes`() {
        assertEquals(0xFFAA00, classRgb(DungeonClass.ARCHER)) // §6 gold
        assertEquals(0xAA0000, classRgb(DungeonClass.BERSERK)) // §4 dark red
        assertEquals(0xFF55FF, classRgb(DungeonClass.HEALER)) // §d light purple
        assertEquals(0x55FFFF, classRgb(DungeonClass.MAGE)) // §b aqua
        assertEquals(0x00AA00, classRgb(DungeonClass.TANK)) // §2 dark green
    }

    @Test
    fun `the title is only white on a class-coloured panel`() {
        assertFalse(LeapConfig(cardBackground = LeapCardBackground.NONE).cardTitleIsWhite)
        assertFalse(LeapConfig(cardBackground = LeapCardBackground.DARK).cardTitleIsWhite)
        assertTrue(LeapConfig(cardBackground = LeapCardBackground.CLASS_COLOR).cardTitleIsWhite)
    }

    @Test
    fun `turning the panel off keeps the class-coloured title`() {
        // The panel and the title are independent: NONE removes the fill, not the class colour.
        assertNull(panelRgb(LeapCardBackground.NONE, DungeonClass.ARCHER))
        assertFalse(LeapConfig(cardBackground = LeapCardBackground.NONE).cardTitleIsWhite)
    }

    // Odin parity: the dark panel is a 75% sheet, but the class-coloured one is fully opaque. Deriving
    // both from one shared 0xBF is the reported bug (washed-out class panels).
    @Test
    fun `the panel alpha is owned by the background mode`() {
        assertEquals(0, panelAlpha(LeapCardBackground.NONE))
        assertEquals(DARK_PANEL_ALPHA, panelAlpha(LeapCardBackground.DARK))
        assertEquals(0xBF, DARK_PANEL_ALPHA)
        assertEquals(0xFF, panelAlpha(LeapCardBackground.CLASS_COLOR))
    }
}
