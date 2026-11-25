package com.notkeke.dsd.autofill

import java.util.Locale

/**
 * The one place that knows how a Skyblock item id is spelled.
 *
 * Hypixel mixes namespaces (`skyblock:ENDER_PEARL`) with bare ids (`ENDER_PEARL`); every comparison
 * in auto-fill goes through [normalize] so the rule and the inventory agree.
 */
object SkyblockItemIds {

    const val SKYBLOCK_PREFIX: String = "skyblock:"

    /** Trims, strips a `skyblock:` prefix and upper-cases, matching DSD's ids. */
    fun normalize(raw: String): String {
        val trimmed = raw.trim()
        val body = if (trimmed.startsWith(SKYBLOCK_PREFIX, ignoreCase = true)) {
            trimmed.substring(SKYBLOCK_PREFIX.length)
        } else {
            trimmed
        }
        return body.uppercase(Locale.ROOT)
    }

    /**
     * Vanilla fallback for an item without any Skyblock marker: `minecraft:ender_pearl` becomes
     * `ENDER_PEARL`, which is also how Hypixel names the plain vanilla item.
     */
    fun vanillaFallback(registryId: String): String =
        registryId.substringAfterLast(':').uppercase(Locale.ROOT)

    /** Extracts an id from an `item_name`/`custom_name` translate key, or `null` for other keys. */
    fun fromTranslateKey(key: String?): String? {
        val trimmed = key?.trim().orEmpty()
        if (!trimmed.startsWith(SKYBLOCK_PREFIX, ignoreCase = true)) return null
        return normalize(trimmed).ifEmpty { null }
    }

    /**
     * Pure identity precedence from the spec, first match wins:
     * `custom_data.id` → name translate key → legacy `ExtraAttributes.id` → vanilla registry id.
     *
     * Kept Minecraft-free so a 26.x data-component rename cannot silently change the order: the
     * `mc/` adapter only extracts the four raw strings and this function decides.
     */
    fun resolve(
        customDataId: String?,
        nameKey: String?,
        legacyId: String?,
        registryId: String?,
    ): String? {
        normalizeOrNull(customDataId)?.let { return it }
        fromTranslateKey(nameKey)?.let { return it }
        normalizeOrNull(legacyId)?.let { return it }
        val registry = registryId?.trim().orEmpty()
        if (registry.isEmpty()) return null
        return vanillaFallback(registry).ifEmpty { null }
    }

    private fun normalizeOrNull(raw: String?): String? =
        raw?.let { normalize(it).ifEmpty { null } }
}
