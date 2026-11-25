package com.notkeke.dsd.leap

/**
 * Keeps the current teammate snapshot from the player-info (tab) list.
 *
 * Ported from Odin's `DungeonUtils.getDungeonTeammates` (BSD-3-Clause) — see NOTICE. The merge exists
 * because Hypixel replaces a dead player's class with `DEAD`: the roster remembers the class and level
 * it saw before the death so the leap menu can keep them in their quadrant and only swap the subtitle
 * for `DEAD`.
 *
 * @param localName the client's own player name, excluded from the snapshot (`null` before login).
 */
class TeammateRoster(private val localName: () -> String? = { null }) {

    private var snapshot: List<DungeonPlayer> = emptyList()

    /** Teammates from the most recent [update]. */
    fun current(): List<DungeonPlayer> = snapshot

    /**
     * Replaces the snapshot with the teammates found in [lines] (one tab-list display name per entry).
     * Players that are no longer listed are dropped; unrecognised lines are ignored.
     */
    fun update(lines: List<String>): List<DungeonPlayer> {
        val known = snapshot.associateBy { it.name }
        val seen = mutableSetOf<String>()
        val self = localName()

        snapshot = lines.mapNotNull { line ->
            val parsed = TeammateParser.parseTabLine(line) ?: return@mapNotNull null
            if (self != null && parsed.name.equals(self, ignoreCase = true)) return@mapNotNull null
            if (!seen.add(parsed.name)) return@mapNotNull null
            merge(parsed, known[parsed.name])
        }
        return snapshot
    }

    fun clear() {
        snapshot = emptyList()
    }

    private fun merge(parsed: DungeonPlayer, previous: DungeonPlayer?): DungeonPlayer {
        if (previous == null) return parsed

        val clazz = when {
            parsed.isDead || !parsed.clazz.isPlayable -> previous.clazz
            else -> parsed.clazz
        }
        val level = if (parsed.level >= 0) parsed.level else previous.level
        return parsed.copy(clazz = clazz, level = level)
    }
}
