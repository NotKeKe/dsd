package com.notkeke.dsd.ui

import com.notkeke.dsd.core.config.AutofillConfig
import com.notkeke.dsd.core.config.AutofillRule

/** The three inputs of the auto-fill "add rule" form, used as keys of the inline error map. */
enum class AutofillField { ITEM_ID, TARGET, TRIGGER }

sealed interface AutofillEditResult {
    data class Added(val index: Int) : AutofillEditResult
    data class Updated(val index: Int) : AutofillEditResult
    data class Invalid(val errors: Map<AutofillField, String>) : AutofillEditResult
    data object InvalidIndex : AutofillEditResult
}

/**
 * Pure editing operations for the auto-fill rule list.
 *
 * Validation rules from `docs/spec/autofill-block.md`:
 * * `itemId` is trimmed and upper-cased and must not be empty,
 * * `targetCount` must parse as an integer >= 1,
 * * `trigger` must not be blank.
 *
 * Rules are appended, so the configured order (the display order) is preserved.
 */
class AutofillEditorModel(private val config: AutofillConfig) {

    val rules: List<AutofillRule> get() = config.rules

    fun add(itemId: String, target: String, trigger: String): AutofillEditResult {
        val validated = validate(itemId, target, trigger)
        if (validated.errors.isNotEmpty()) return AutofillEditResult.Invalid(validated.errors)

        config.rules.add(AutofillRule(validated.itemId, validated.target, validated.trigger, true))
        return AutofillEditResult.Added(config.rules.lastIndex)
    }

    fun update(index: Int, itemId: String, target: String, trigger: String): AutofillEditResult {
        if (index !in config.rules.indices) return AutofillEditResult.InvalidIndex

        val validated = validate(itemId, target, trigger)
        if (validated.errors.isNotEmpty()) return AutofillEditResult.Invalid(validated.errors)

        val rule = config.rules[index]
        rule.itemId = validated.itemId
        rule.targetCount = validated.target
        rule.trigger = validated.trigger
        return AutofillEditResult.Updated(index)
    }

    /** Pauses/resumes a rule (the `enabled` flag) without touching its values. */
    fun toggle(index: Int): Boolean {
        if (index !in config.rules.indices) return false
        config.rules[index].enabled = !config.rules[index].enabled
        return true
    }

    fun remove(index: Int): Boolean {
        if (index !in config.rules.indices) return false
        config.rules.removeAt(index)
        return true
    }

    private data class Validated(
        val itemId: String,
        val target: Int,
        val trigger: String,
        val errors: Map<AutofillField, String>,
    )

    private fun validate(itemId: String, target: String, trigger: String): Validated {
        val errors = linkedMapOf<AutofillField, String>()

        val normalizedId = itemId.trim().uppercase()
        if (normalizedId.isEmpty()) errors[AutofillField.ITEM_ID] = ERROR_ITEM_ID

        val targetCount = target.trim().toIntOrNull()
        if (targetCount == null || targetCount < 1) errors[AutofillField.TARGET] = ERROR_TARGET

        val normalizedTrigger = trigger.trim()
        if (normalizedTrigger.isEmpty()) errors[AutofillField.TRIGGER] = ERROR_TRIGGER

        return Validated(normalizedId, targetCount ?: 1, normalizedTrigger, errors)
    }

    companion object {
        const val ERROR_ITEM_ID: String = "dsd.error.autofill.item_id"
        const val ERROR_TARGET: String = "dsd.error.autofill.target"
        const val ERROR_TRIGGER: String = "dsd.error.autofill.trigger"
    }
}
