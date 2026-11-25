package com.notkeke.dsd.autofill

import com.notkeke.dsd.core.config.AutofillRule

/** One item that has to be refilled, with the amount `/gfs` must request. */
data class Refill(val itemId: String, val current: Int, val target: Int, val need: Int)

/**
 * Turns the configured rules into the refills that are actually due.
 *
 * Rule order is preserved (it is the persisted display order), rules may share an item id, and
 * disabled or already-satisfied rules are dropped. A missing count means "none in the inventory".
 */
object AutofillPlanner {

    fun plan(rules: List<AutofillRule>, counts: Map<String, Int>): List<Refill> =
        rules.mapNotNull { rule ->
            val target = rule.targetCount
            if (!rule.enabled || target < 1) return@mapNotNull null
            // Rules may be stored as "ender_pearl" or "skyblock:ENDER_PEARL"; counts use the
            // normalised id, so normalise here too or the item looks permanently missing.
            val itemId = SkyblockItemIds.normalize(rule.itemId)
            if (itemId.isEmpty()) return@mapNotNull null
            val current = counts[itemId] ?: 0
            if (current >= target) return@mapNotNull null
            Refill(itemId = itemId, current = current, target = target, need = target - current)
        }
}
