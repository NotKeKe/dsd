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
        return root
    }
}
