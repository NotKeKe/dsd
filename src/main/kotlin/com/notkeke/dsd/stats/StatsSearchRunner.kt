package com.notkeke.dsd.stats

import com.notkeke.dsd.core.config.ConfigStore
import com.notkeke.dsd.core.text.RichText
import com.notkeke.dsd.core.util.PlayerName

/**
 * The shared lookup-and-print flow behind `/dsd search <player>`, the UI Search page and the automatic
 * party-finder display.
 *
 * Printing is injected, so the exact message sequence is unit-testable without chat or Minecraft:
 * a manual search announces `Searching for <name>...` **before** the network lookup starts, while the
 * party-finder path prints only the stats block. An invalid name never reaches the network.
 */
internal class StatsSearchRunner(
    private val config: ConfigStore,
    private val service: StatsService,
    private val print: (List<RichText>) -> Unit,
    /** Turns parsed stats into the fully decoded model (NBT containers); identity in pure tests. */
    private val compose: (PlayerDungeonStats) -> PlayerDungeonStats = { it },
) {

    suspend fun search(rawName: String) {
        val name = PlayerName.normalize(rawName)
        if (name == null) {
            print(listOf(StatsMessages.error(StatsMessages.INVALID_PLAYER_NAME)))
            return
        }
        print(listOf(StatsMessages.searching(name)))
        print(lookupLines(name))
    }

    /** Automatic party-finder display: same output, but never the searching announcement. */
    suspend fun display(name: String) {
        print(lookupLines(name))
    }

    private suspend fun lookupLines(name: String): List<RichText> =
        when (val result = service.lookup(name)) {
            is ParseResult.Success -> formatLines(result.value)
            is ParseResult.Failure -> listOf(StatsMessages.error(result.message))
        }

    private fun formatLines(stats: PlayerDungeonStats): List<RichText> {
        val statsConfig = config.config.stats
        return StatsFormatter.format(
            compose(stats),
            showFloorHover = statsConfig.showFloorHover,
            showArmorHover = statsConfig.showArmorHover,
            showOwnedHover = statsConfig.showOwnedHover,
        )
    }
}
