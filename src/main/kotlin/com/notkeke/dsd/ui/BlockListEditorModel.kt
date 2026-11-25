package com.notkeke.dsd.ui

import com.notkeke.dsd.core.config.BlockConfig
import com.notkeke.dsd.core.config.BlockEntry
import com.notkeke.dsd.core.util.PlayerName
import java.time.Instant

sealed interface BlockEditResult {
    data class Added(val index: Int) : BlockEditResult
    data object InvalidName : BlockEditResult
    data object Duplicate : BlockEditResult
}

/**
 * Pure editing operations for the block list.
 *
 * Validation rules from `docs/spec/autofill-block.md` and `docs/spec/ui.md`:
 * * the name must be a legal Minecraft name (3-16 chars, `[A-Za-z0-9_]`),
 * * names are stored lower-case and duplicates are rejected case-insensitively,
 * * an empty reason falls back to the kick-line default.
 */
class BlockListEditorModel(
    private val config: BlockConfig,
    private val nowIso: () -> String = { Instant.now().toString() },
) {

    val entries: List<BlockEntry> get() = config.entries

    fun add(name: String, reason: String): BlockEditResult {
        val normalized = PlayerName.normalize(name) ?: return BlockEditResult.InvalidName
        val lowerCaseName = normalized.lowercase()
        if (config.entries.any { it.name.equals(lowerCaseName, ignoreCase = true) }) {
            return BlockEditResult.Duplicate
        }

        config.entries.add(
            BlockEntry(
                uuid = "",
                name = lowerCaseName,
                reason = normalizeReason(reason),
                addedAt = nowIso(),
            ),
        )
        return BlockEditResult.Added(config.entries.lastIndex)
    }

    fun remove(index: Int): Boolean {
        if (index !in config.entries.indices) return false
        config.entries.removeAt(index)
        return true
    }

    /** Inline reason editing; blank clears back to the default kick reason. */
    fun updateReason(index: Int, reason: String): Boolean {
        if (index !in config.entries.indices) return false
        config.entries[index].reason = normalizeReason(reason)
        return true
    }

    private fun normalizeReason(reason: String): String =
        reason.trim().ifEmpty { DEFAULT_REASON }

    companion object {
        /** Same default as the auto-kick line when the user gave no reason. */
        const val DEFAULT_REASON: String = "You are on the block list"
    }
}
