package com.notkeke.dsd.leap

/**
 * Menu takeover gate, from `docs/spec/leap.md` §3: the custom leap menu is active only while the
 * open screen title is one of the two vanilla leap screens.
 *
 * Title matching is deliberately exact — no trimming, no case folding, no substring search — so
 * unrelated containers that happen to mention leaps are never taken over.
 */
object LeapMenuGate {

    /** Vanilla screen titles the custom leap menu replaces. */
    val SUPPORTED_TITLES: Set<String> = setOf("Spirit Leap", "Teleport to Player")

    /** `true` when [title] names a vanilla leap screen; `null` and near-misses are `false`. */
    fun isLeapTitle(title: String?): Boolean = title != null && title in SUPPORTED_TITLES

    /**
     * `true` when the custom menu replaces the vanilla screen: the `leap.enabled` switch is on, the
     * screen is a leap screen, and its cards hold at least one player. With the switch off or no
     * teammates the vanilla screen is shown unchanged.
     *
     * [enabled] is the live `leap.enabled` setting; it has no default so every call site has to pass
     * the real config value instead of silently assuming the feature is on.
     */
    fun takesOver(title: String?, slots: List<DungeonPlayer>, enabled: Boolean): Boolean =
        enabled && isLeapTitle(title) && slots.any { !it.isEmpty }
}
