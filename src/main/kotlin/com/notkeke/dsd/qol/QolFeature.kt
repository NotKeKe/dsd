package com.notkeke.dsd.qol

import com.notkeke.dsd.core.config.ConfigStore
import com.notkeke.dsd.core.config.LagDetectorConfig
import org.slf4j.LoggerFactory

/** Where a lag alert goes. The Minecraft layer implements it as a party-chat command. */
fun interface LagAlertOutput {
    fun sendPartyMessage(message: String)

    companion object {
        val NOOP: LagAlertOutput = LagAlertOutput { _ -> }
    }
}

/**
 * QOL feature wiring: reads the live lag-detector settings, owns the pure [TpsLagDetector], and
 * forwards its alerts to the installed [LagAlertOutput].
 *
 * All game-specific gating (Hypixel, active party, world changes) lives in the Minecraft adapter;
 * this class still guards every entry point so a config or output failure can never escape an
 * event handler. Changing any tuning value or turning the feature off rebuilds the detector, so a
 * packet gap from the old configuration can never cause a stale alert.
 */
object QolFeature {

    const val LAG_MESSAGE: String = "DSD> lag detected"

    private data class Settings(
        val thresholdTps: Double,
        val sustainedMs: Long,
        val resendIntervalMs: Long,
    )

    private val logger = LoggerFactory.getLogger(QolFeature::class.java)

    private var configStore: ConfigStore? = null
    private var output: LagAlertOutput = LagAlertOutput.NOOP
    private var detector: TpsLagDetector? = null
    private var activeSettings: Settings? = null

    /** Binds the live config and resets detector state; output is installed separately. */
    fun init(config: ConfigStore) {
        configStore = config
        output = LagAlertOutput.NOOP
        detector = null
        activeSettings = null
    }

    /** Installs the party-chat sender (tests install a recording fake). */
    fun installOutput(sink: LagAlertOutput) {
        output = sink
    }

    /** Feeds a received server time-sync packet timestamp in milliseconds. */
    fun onServerTimePacket(nowMs: Long) {
        val current = currentDetector() ?: return
        val due = runCatching { current.onServerTimePacket(nowMs) }.getOrElse { error ->
            logger.warn("[DSD] lag detector packet handling failed", error)
            false
        }
        if (due) sendAlert()
    }

    /** Polls the open sync interval timestamp in milliseconds. */
    fun onTick(nowMs: Long) {
        val current = currentDetector() ?: return
        val due = runCatching { current.onTick(nowMs) }.getOrElse { error ->
            logger.warn("[DSD] lag detector tick handling failed", error)
            false
        }
        if (due) sendAlert()
    }

    /** Forgets the baseline, low timer and cooldown without changing settings or the output sink. */
    fun onWorldUnload() {
        runCatching { detector?.reset() }
            .onFailure { logger.warn("[DSD] lag detector reset failed", it) }
    }

    private fun sendAlert() {
        runCatching { output.sendPartyMessage(LAG_MESSAGE) }
            .onFailure { logger.warn("[DSD] lag alert could not be sent", it) }
    }

    private fun currentDetector(): TpsLagDetector? {
        val store = configStore ?: return null
        val lag = store.config.qol.lagDetector
        if (!lag.enabled) {
            detector = null
            activeSettings = null
            return null
        }

        val settings = settingsOf(lag)
        val existing = detector
        if (existing != null && settings == activeSettings) return existing

        activeSettings = settings
        return TpsLagDetector(
            thresholdTps = settings.thresholdTps,
            sustainedMs = settings.sustainedMs,
            resendIntervalMs = settings.resendIntervalMs,
        ).also { detector = it }
    }

    /** Clamps hand-edited or malformed config values to the ranges documented in docs/spec/qol.md. */
    private fun settingsOf(lag: LagDetectorConfig): Settings {
        val threshold = lag.thresholdTps
            .takeIf { it.isFinite() }
            ?.coerceIn(
                TpsLagDetector.MIN_THRESHOLD_TPS.toFloat(),
                TpsLagDetector.MAX_THRESHOLD_TPS.toFloat(),
            )
            ?.toDouble()
            ?: TpsLagDetector.DEFAULT_THRESHOLD_TPS
        return Settings(
            thresholdTps = threshold,
            sustainedMs = lag.durationSeconds.coerceIn(1, 10).toLong() * 1_000L,
            resendIntervalMs = lag.resendSeconds.coerceIn(1, 60).toLong() * 1_000L,
        )
    }
}
