package com.notkeke.dsd.autofill

import com.notkeke.dsd.core.config.AutofillRule
import com.notkeke.dsd.core.config.MatchMode

/**
 * Compares a chat line with a configured auto-fill trigger.
 *
 * DSD's triggers were typed by hand against `latest.log` text, so matching stays deliberately dumb:
 * trimmed string equality (default) or a plain substring test, case-sensitive, no wildcards/regex.
 */
object TriggerMatcher {

    fun matches(rule: AutofillRule, chatText: String, mode: MatchMode): Boolean {
        val trigger = rule.trigger.trim()
        if (trigger.isEmpty()) return false
        val text = chatText.trim()
        return when (mode) {
            MatchMode.EXACT -> text == trigger
            MatchMode.CONTAINS -> text.contains(trigger)
        }
    }
}
