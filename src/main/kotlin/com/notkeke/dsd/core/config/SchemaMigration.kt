package com.notkeke.dsd.core.config

import com.google.gson.JsonObject

/**
 * Forward migration of persisted documents.
 *
 * Every decode normalises to [DsdConfig.CURRENT_SCHEMA]; adding a field only requires a default on
 * the data class, while a structural change gets a step here.
 */
object SchemaMigration {

    fun migrate(root: JsonObject): JsonObject {
        val version = root.get("schemaVersion")?.takeIf { it.isJsonPrimitive }?.asInt ?: 0
        if (version >= DsdConfig.CURRENT_SCHEMA) return root

        // v0 (no version) -> v1: pure addition of defaults, nothing to move.
        // v1 -> v2: `ui.debugSampleStats` was removed (it was a toggle that never triggered anything;
        // the General page exposes an explicit "Show sample stats" button instead). Unknown keys are
        // ignored by the decoder, so the old field simply disappears on the next save.
        // v2 -> v3: `leap.announceOnManualLeap` was removed (it duplicated the click message), and
        // `leap.drawBackground` was added (default off: no translucent black panel behind the cards).
        // v3 -> v4: `leap.drawBackground` + `leap.colorStyle` were replaced by the single
        // `leap.cardBackground` enum (NONE / DARK / CLASS_COLOR). The old booleans are dropped instead of
        // being mapped: `drawBackground = false` used to mean "no panel *and* no class colour", which is
        // now `NONE`, so the default already matches the only unambiguous reading.
        return root
    }
}
