package com.notkeke.dsd.core.config

import com.google.gson.GsonBuilder
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * JSON (de)serialisation for [DsdConfig].
 *
 * Decoding is intentionally hand-written instead of reflective: it guarantees that every missing,
 * mistyped or unknown field degrades to its documented default instead of producing a half-built
 * object, which is what keeps a user's config safe across updates.
 */
object ConfigCodec {

    private val gson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()

    fun encode(config: DsdConfig): String = gson.toJson(config)

    /** True when [raw] is a JSON object this codec can attempt to read. */
    fun isReadable(raw: String): Boolean = extractObject(raw) != null

    fun decode(raw: String): DsdConfig {
        val root = extractObject(raw) ?: return DsdConfig()
        val migrated = SchemaMigration.migrate(root)
        val defaults = DsdConfig()

        return DsdConfig(
            schemaVersion = DsdConfig.CURRENT_SCHEMA,
            api = migrated.obj("api")?.let { section ->
                ApiConfig(
                    key = section.str("key", defaults.api.key),
                    cacheTtlSeconds = section.int("cacheTtlSeconds", defaults.api.cacheTtlSeconds),
                )
            } ?: defaults.api,
            stats = migrated.obj("stats")?.let { section ->
                StatsConfig(
                    onPartyFinderJoin = section.bool("onPartyFinderJoin", defaults.stats.onPartyFinderJoin),
                    showArmorHover = section.bool("showArmorHover", defaults.stats.showArmorHover),
                    showFloorHover = section.bool("showFloorHover", defaults.stats.showFloorHover),
                    showOwnedHover = section.bool("showOwnedHover", defaults.stats.showOwnedHover),
                )
            } ?: defaults.stats,
            block = migrated.obj("block")?.let { section ->
                BlockConfig(
                    entries = decodeEntries(section),
                    kickMode = section.enumValue("kickMode", defaults.block.kickMode),
                    sendKickLine = section.bool("sendKickLine", defaults.block.sendKickLine),
                    informReason = section.bool("informReason", defaults.block.informReason),
                )
            } ?: defaults.block,
            leap = migrated.obj("leap")?.let { section ->
                LeapConfig(
                    enabled = section.bool("enabled", defaults.leap.enabled),
                    template = section.str("template", defaults.leap.template),
                    channel = section.enumValue("channel", defaults.leap.channel),
                    sendOnClick = section.bool("sendOnClick", defaults.leap.sendOnClick),
                    sorting = section.enumValue("sorting", defaults.leap.sorting),
                    customOrder = section.stringList("customOrder"),
                    keybindMode = section.enumValue("keybindMode", defaults.leap.keybindMode),
                    scale = section.float("scale", defaults.leap.scale),
                    cardBackground = section.enumValue("cardBackground", defaults.leap.cardBackground),
                    previewBackdrop = section.enumValue("previewBackdrop", defaults.leap.previewBackdrop),
                    onlyClass = section.bool("onlyClass", defaults.leap.onlyClass),
                )
            } ?: defaults.leap,
            autofill = migrated.obj("autofill")?.let { section ->
                AutofillConfig(
                    rules = decodeRules(section),
                    matchMode = section.enumValue("matchMode", defaults.autofill.matchMode),
                    commandDelayMs = section.int("commandDelayMs", defaults.autofill.commandDelayMs),
                )
            } ?: defaults.autofill,
            qol = migrated.obj("qol")?.let { section ->
                QolConfig(
                    lagDetector = section.obj("lagDetector")?.let { detector ->
                        LagDetectorConfig(
                            enabled = detector.bool("enabled", defaults.qol.lagDetector.enabled),
                            thresholdTps = detector.float("thresholdTps", defaults.qol.lagDetector.thresholdTps),
                            durationSeconds = detector.float("durationSeconds", defaults.qol.lagDetector.durationSeconds),
                            resendSeconds = detector.int("resendSeconds", defaults.qol.lagDetector.resendSeconds),
                        )
                    } ?: defaults.qol.lagDetector,
                )
            } ?: defaults.qol,
            ui = migrated.obj("ui")?.let { section ->
                UiConfig(
                    openKey = section.str("openKey", defaults.ui.openKey),
                )
            } ?: defaults.ui,
        )
    }

    private fun extractObject(raw: String): JsonObject? {
        if (raw.isBlank()) return null
        val element = runCatching { JsonParser.parseString(raw) }.getOrNull() ?: return null
        return if (element.isJsonObject) element.asJsonObject else null
    }

    private fun decodeEntries(section: JsonObject): MutableList<BlockEntry> {
        val array = section.array("entries") ?: return mutableListOf()
        return array.mapNotNull { element ->
            element.takeIf { it.isJsonObject }?.asJsonObject?.let { entry ->
                BlockEntry(
                    uuid = entry.str("uuid", ""),
                    name = entry.str("name", ""),
                    reason = entry.str("reason", ""),
                    addedAt = entry.str("addedAt", ""),
                )
            }
        }.toMutableList()
    }

    private fun decodeRules(section: JsonObject): MutableList<AutofillRule> {
        val array = section.array("rules") ?: return mutableListOf()
        return array.mapNotNull { element ->
            element.takeIf { it.isJsonObject }?.asJsonObject?.let { rule ->
                val itemId = rule.str("itemId", "")
                if (itemId.isEmpty()) return@let null
                AutofillRule(
                    itemId = itemId,
                    targetCount = rule.int("targetCount", 1),
                    trigger = rule.str("trigger", ""),
                    enabled = rule.bool("enabled", true),
                )
            }
        }.toMutableList()
    }

    // --- JSON helpers -------------------------------------------------------

    private fun JsonObject.obj(key: String): JsonObject? =
        get(key)?.takeIf { it.isJsonObject }?.asJsonObject

    private fun JsonObject.array(key: String): JsonArray? =
        get(key)?.takeIf { it.isJsonArray }?.asJsonArray

    private fun JsonObject.stringList(key: String): MutableList<String> {
        val array = array(key) ?: return mutableListOf()
        return array.mapNotNull { element ->
            if (element.isJsonPrimitive && element.asJsonPrimitive.isString) element.asString else null
        }.toMutableList()
    }

    private fun JsonObject.str(key: String, default: String): String {
        val element = get(key) ?: return default
        // Require a real JSON string: a number/boolean in a string field is a corrupted config, not a value.
        return if (element.isJsonPrimitive && element.asJsonPrimitive.isString) element.asString else default
    }

    private fun JsonObject.bool(key: String, default: Boolean): Boolean {
        val element = get(key) ?: return default
        return if (element.isJsonPrimitive && element.asJsonPrimitive.isBoolean) element.asBoolean else default
    }

    private fun JsonObject.int(key: String, default: Int): Int {
        val element = get(key) ?: return default
        return if (element.isJsonPrimitive && element.asJsonPrimitive.isNumber) element.asInt else default
    }

    private fun JsonObject.float(key: String, default: Float): Float {
        val element = get(key) ?: return default
        return if (element.isJsonPrimitive && element.asJsonPrimitive.isNumber) element.asFloat else default
    }

    private inline fun <reified E : Enum<E>> JsonObject.enumValue(key: String, default: E): E {
        val raw = str(key, default.name)
        return runCatching { enumValueOf<E>(raw.trim().uppercase()) }.getOrDefault(default)
    }
}
