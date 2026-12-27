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
        // the Stats Display page exposes an explicit "Show sample stats" button instead). Unknown keys
        // are ignored by the decoder, so the old field simply disappears on the next save.
        // v2 -> v3: `leap.announceOnManualLeap` was removed (it duplicated the click message), and
        // `leap.drawBackground` was added (default off: no translucent black panel behind the cards).
        // v3 -> v4: `leap.drawBackground` + `leap.colorStyle` were replaced by the single
        // `leap.cardBackground` enum (NONE / DARK / CLASS_COLOR). The old pair maps onto the enum
        // one-to-one, so below the booleans are translated instead of dropped — otherwise every user who
        // already had a panel would silently lose it on the next save.
        // Old files store `drawBackground` + `colorStyle`; map them so an existing look survives the
        // upgrade instead of silently falling back to "no panel".
        if (root.has("leap")) {
            val leap = root.getAsJsonObject("leap")
            if (leap.has("drawBackground") || leap.has("colorStyle")) {
                if (!leap.has("cardBackground")) {
                    val draw = leap.booleanOrNull("drawBackground") ?: false
                    val classColour = leap.booleanOrNull("colorStyle") ?: false
                    leap.addProperty(
                        "cardBackground",
                        when {
                            !draw -> LeapCardBackground.NONE.name
                            classColour -> LeapCardBackground.CLASS_COLOR.name
                            else -> LeapCardBackground.DARK.name
                        },
                    )
                }
                leap.remove("drawBackground")
                leap.remove("colorStyle")
            }
        }

        // v4 -> v5: `block.autoKick` (boolean) became `block.kickMode` (OFF / MANUAL / AUTO);
        // true maps to AUTO and false (or a missing value) maps to OFF.
        migrateBlockKickMode(root)
        return root
    }

    private fun migrateBlockKickMode(root: JsonObject) {
        val block = root.get("block")?.takeIf { it.isJsonObject }?.asJsonObject ?: return
        if (!block.has("kickMode")) {
            val wasEnabled = block.booleanOrNull("autoKick") ?: false
            block.addProperty("kickMode", if (wasEnabled) BlockKickMode.AUTO.name else BlockKickMode.OFF.name)
        }
        block.remove("autoKick")
    }

    private fun JsonObject.booleanOrNull(key: String): Boolean? {
        val element = get(key) ?: return null
        return if (element.isJsonPrimitive && element.asJsonPrimitive.isBoolean) element.asBoolean else null
    }
}
