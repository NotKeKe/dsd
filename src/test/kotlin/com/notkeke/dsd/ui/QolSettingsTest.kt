package com.notkeke.dsd.ui

import com.notkeke.dsd.core.config.DsdConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** The QOL tab's first feature: the TPS lag detector and its threshold controls. */
class QolSettingsTest {

    private val config = DsdConfig()

    private fun options(): List<OptionSpec> =
        SettingsModel.categories(config).single { it.id == "qol" }
            .groups.flatMap { it.options }

    private fun option(id: String): OptionSpec = options().single { it.id == id }

    private inline fun <reified T : OptionSpec> typed(id: String): T = option(id) as T

    @Test
    fun `QOL features live in a collapsible group so future features can fold`() {
        val category = SettingsModel.categories(config).single { it.id == "qol" }

        assertTrue(category.options.isEmpty(), "QOL options belong inside feature groups")
        val group = category.groups.single()
        assertEquals("qol.lagDetector", group.id)
        assertEquals("dsd.group.qol.lag_detector", group.titleKey)
        assertEquals("dsd.group.qol.lag_detector.description", group.descriptionKey)
        assertTrue(group.collapsed, "feature groups start folded to keep the QOL tab compact")
        assertEquals(
            listOf(
                "qol.lagDetector.enabled",
                "qol.lagDetector.thresholdTps",
                "qol.lagDetector.durationSeconds",
                "qol.lagDetector.resendSeconds",
            ),
            group.options.map { it.id },
        )
    }

    @Test
    fun `the QOL tab starts with an enabled lag detector toggle`() {
        val spec = typed<BooleanOptionSpec>("qol.lagDetector.enabled")

        assertEquals("dsd.option.qol.lag_detector.enabled", spec.labelKey)
        assertNotNull(spec.descriptionKey)
        assertEquals(OptionKind.BOOLEAN, spec.kind)
        assertTrue(spec.getter())
        assertTrue(spec.available())

        spec.setter(false)
        assertFalse(config.qol.lagDetector.enabled)
        assertFalse(spec.getter())
    }

    @Test
    fun `the lag threshold defaults to 18 TPS and the sliders expose friendly ranges`() {
        val threshold = typed<FloatSliderOptionSpec>("qol.lagDetector.thresholdTps")
        assertEquals(18.0f, threshold.getter())
        assertEquals(1.0f, threshold.min)
        assertEquals(20.0f, threshold.max)
        assertEquals(0.5f, threshold.step)
        threshold.setter(0.1f)
        assertEquals(1.0f, config.qol.lagDetector.thresholdTps)
        threshold.setter(21.0f)
        assertEquals(20.0f, config.qol.lagDetector.thresholdTps)
        threshold.setter(15.5f)
        assertEquals(15.5f, config.qol.lagDetector.thresholdTps)

        val duration = typed<FloatSliderOptionSpec>("qol.lagDetector.durationSeconds")
        assertEquals(1.0f, duration.getter())
        assertEquals(0.1f, duration.min)
        assertEquals(10.0f, duration.max)
        assertEquals(0.1f, duration.step)
        duration.setter(0f)
        assertEquals(0.1f, config.qol.lagDetector.durationSeconds)
        duration.setter(99f)
        assertEquals(10.0f, config.qol.lagDetector.durationSeconds)
        duration.setter(0.5f)
        assertEquals(0.5f, config.qol.lagDetector.durationSeconds)

        val resend = typed<IntSliderOptionSpec>("qol.lagDetector.resendSeconds")
        assertEquals(5, resend.getter())
        assertEquals(1, resend.min)
        assertEquals(60, resend.max)
        assertEquals(1, resend.step)
        resend.setter(0)
        assertEquals(1, config.qol.lagDetector.resendSeconds)
        resend.setter(99)
        assertEquals(60, config.qol.lagDetector.resendSeconds)
    }

    @Test
    fun `the lag tuning sliders are disabled while the detector is off`() {
        val tuning = listOf(
            "qol.lagDetector.thresholdTps",
            "qol.lagDetector.durationSeconds",
            "qol.lagDetector.resendSeconds",
        )
        tuning.forEach { id -> assertTrue(option(id).available(), "$id should start enabled") }

        typed<BooleanOptionSpec>("qol.lagDetector.enabled").setter(false)
        tuning.forEach { id -> assertFalse(option(id).available(), "$id should be disabled") }

        typed<BooleanOptionSpec>("qol.lagDetector.enabled").setter(true)
        tuning.forEach { id -> assertTrue(option(id).available(), "$id should be re-enabled") }
    }

    @Test
    fun `every lag detector option explains itself in English`() {
        val ids = listOf(
            "qol.lagDetector.enabled",
            "qol.lagDetector.thresholdTps",
            "qol.lagDetector.durationSeconds",
            "qol.lagDetector.resendSeconds",
        )
        ids.forEach { id -> assertNotNull(option(id).descriptionKey, "missing tooltip for $id") }
    }
}
