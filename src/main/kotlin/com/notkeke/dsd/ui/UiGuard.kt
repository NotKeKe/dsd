package com.notkeke.dsd.ui

import com.notkeke.dsd.core.text.RichText
import com.notkeke.dsd.core.text.Span
import com.notkeke.dsd.core.text.TextColor
import com.notkeke.dsd.core.text.TextStyle
import com.notkeke.dsd.mc.McChat
import net.fabricmc.loader.api.FabricLoader

/**
 * The settings UI is a **soft** dependency: YACL is compiled against but never bundled or required.
 *
 * Every entry point (the `/dsd` command, the keybind, ModMenu) must ask [isConfigUiAvailable] before
 * touching any YACL type, so a user without YACL keeps every other feature and gets exactly one
 * friendly chat line explaining how to get the UI.
 */
object UiGuard {

    /**
     * YACL registers itself as `yet_another_config_lib_v3`; `yacl` is only the Modrinth slug and some
     * older/repackaged builds used `yacl`. Accept every id we have seen in the wild.
     */
    val YACL_MOD_IDS: List<String> = listOf("yet_another_config_lib_v3", "yacl", "yacl3")

    /** Kept for callers/tests that used the old single-id constant. */
    const val YACL_MOD_ID: String = "yacl"

    /** Exact user-facing text from `docs/spec/ui.md`. */
    const val MISSING_YACL_NOTICE: String = "DSD> Install YACL to use the settings UI."

    private var missingNoticeClaimed = false

    /** Pure availability decision; the caller supplies the loader fact so this stays unit-testable. */
    fun isConfigUiAvailable(yaclLoaded: Boolean): Boolean = yaclLoaded

    /**
     * One-shot guard for the missing-YACL notice: the first caller in this game session gets `true`
     * and is responsible for showing the message; every later caller gets `false`.
     */
    @Synchronized
    fun claimMissingNotice(): Boolean {
        if (missingNoticeClaimed) return false
        missingNoticeClaimed = true
        return true
    }

    /** Live loader check. Never called from unit tests. */
    fun isYaclLoaded(): Boolean = runCatching {
        val loader = FabricLoader.getInstance()
        YACL_MOD_IDS.any(loader::isModLoaded)
    }.getOrDefault(false)

    /** Shows the one-line notice at most once per game session. */
    fun notifyMissingYacl() {
        if (!claimMissingNotice()) return
        McChat.line(
            RichText(
                listOf(
                    Span("DSD> ", TextStyle(color = TextColor.AQUA)),
                    Span("Install YACL to use the settings UI.", TextStyle(color = TextColor.GRAY)),
                ),
            ),
        )
    }
}
