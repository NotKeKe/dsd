package com.notkeke.dsd.block

import com.notkeke.dsd.core.config.BlockEntry
import java.util.Locale

/**
 * Live view over the block list stored in [com.notkeke.dsd.core.config.BlockConfig].
 *
 * The backing list is mutated in place (never copied back), so the settings UI and every feature
 * keep looking at the same [BlockEntry] objects. `add` is an upsert by UUID: re-adding a player
 * refreshes the reason/timestamp without moving the row, which is what DSD's editor showed.
 */
class BlockList(private val backing: MutableList<BlockEntry>) {

    val entries: List<BlockEntry>
        get() = backing

    fun add(uuid: String, name: String, reason: String, addedAt: String) {
        val normalizedUuid = uuid.trim()
        val normalizedName = name.trim().lowercase(Locale.ROOT)
        // A blank UUID (Mojang lookup failed in the editor) must update the existing row by name,
        // not append a second unreachable entry.
        val index = if (normalizedUuid.isEmpty()) {
            if (normalizedName.isEmpty()) -1
            else backing.indexOfFirst { it.name.equals(normalizedName, ignoreCase = true) }
        } else {
            backing.indexOfFirst { sameUuid(it.uuid, normalizedUuid) }
        }
        if (index >= 0) {
            val existing = backing[index]
            if (normalizedUuid.isNotEmpty()) existing.uuid = normalizedUuid
            existing.name = normalizedName
            existing.reason = reason
            existing.addedAt = addedAt
        } else {
            backing += BlockEntry(uuid = normalizedUuid, name = normalizedName, reason = reason, addedAt = addedAt)
        }
    }

    /** Removes by player name or UUID; returns whether a row was removed. */
    fun remove(nameOrUuid: String): Boolean {
        val needle = nameOrUuid.trim()
        if (needle.isEmpty()) return false
        val index = backing.indexOfFirst { it.name.equals(needle, ignoreCase = true) || sameUuid(it.uuid, needle) }
        if (index < 0) return false
        backing.removeAt(index)
        return true
    }

    /**
     * Looks an entry up by player name or by UUID. Both spec call styles
     * (`find(byName = "steve")`, `find(byUuid = "…")`) reach this single method because Kotlin
     * cannot overload two `find(String)` functions; when both are given, the name wins.
     */
    fun find(byName: String = "", byUuid: String = ""): BlockEntry? {
        val nameNeedle = byName.trim()
        if (nameNeedle.isNotEmpty()) {
            backing.firstOrNull { it.name.equals(nameNeedle, ignoreCase = true) }?.let { return it }
        }
        val uuidNeedle = byUuid.trim()
        if (uuidNeedle.isNotEmpty()) {
            backing.firstOrNull { sameUuid(it.uuid, uuidNeedle) }?.let { return it }
        }
        return null
    }

    /** UUIDs are compared without dashes so Mojang's dashed and undashed forms both match. */
    private fun sameUuid(stored: String, candidate: String): Boolean {
        val a = uuidKey(stored)
        return a.isNotEmpty() && a == uuidKey(candidate)
    }

    private fun uuidKey(value: String): String =
        value.trim().replace("-", "").lowercase(Locale.ROOT)
}
