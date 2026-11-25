package com.notkeke.dsd.ui

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The settings UI is a soft dependency: the mod must keep working without YACL, but the user gets
 * exactly one chat notice telling them how to get the UI.
 */
class UiGuardTest {

    @Test
    fun `the config ui is available exactly when yacl is loaded`() {
        assertTrue(UiGuard.isConfigUiAvailable(yaclLoaded = true))
        assertFalse(UiGuard.isConfigUiAvailable(yaclLoaded = false))
    }

    @Test
    fun `the missing-yacl notice text matches the specification`() {
        assertEquals("DSD> Install YACL to use the settings UI.", UiGuard.MISSING_YACL_NOTICE)
    }

    @Test
    fun `the missing-yacl notice is claimed once per session`() {
        assertTrue(UiGuard.claimMissingNotice())
        assertFalse(UiGuard.claimMissingNotice())
        assertFalse(UiGuard.claimMissingNotice())
    }
}
