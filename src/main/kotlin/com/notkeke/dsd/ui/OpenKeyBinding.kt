package com.notkeke.dsd.ui

import com.mojang.blaze3d.platform.InputConstants
import com.notkeke.dsd.Dsd
import net.minecraft.client.KeyMapping

/**
 * Applies `ui.openKey` to the live `key.dsd.open_ui` [KeyMapping] so rebinding in the General page
 * takes effect immediately.
 *
 * `ui.openKey` (in `config/dsd/config.json`) stays the source of truth; `DsdMod` should call [apply]
 * with the stored value after registering the mapping so the choice also survives a restart.
 */
object OpenKeyBinding {

    const val MAPPING_NAME: String = "key.dsd.open_ui"

    /** Returns `false` (and logs) when the string is not a key this client understands. */
    fun apply(keyName: String): Boolean = runCatching {
        val mapping = Dsd.mc.options.keyMappings.firstOrNull { it.name == MAPPING_NAME }
            ?: return@runCatching false
        mapping.setKey(InputConstants.getKey(keyName))
        KeyMapping.resetMapping()
        true
    }.getOrElse { error ->
        Dsd.logger.warn("[{}] ignoring invalid open-ui keybind '{}': {}", Dsd.NAME, keyName, error.toString())
        false
    }
}
