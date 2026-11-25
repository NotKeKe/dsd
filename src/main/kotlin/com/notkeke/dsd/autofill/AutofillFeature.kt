package com.notkeke.dsd.autofill

import com.notkeke.dsd.Dsd
import com.notkeke.dsd.core.chat.ChatBus
import com.notkeke.dsd.core.config.ConfigStore
import com.notkeke.dsd.core.text.RichText
import com.notkeke.dsd.core.text.Span
import com.notkeke.dsd.core.text.TextColor
import com.notkeke.dsd.core.text.TextStyle
import com.notkeke.dsd.core.util.Clock
import com.notkeke.dsd.mc.McChat
import com.notkeke.dsd.mc.McInventory
import org.slf4j.LoggerFactory
import java.util.concurrent.ScheduledThreadPoolExecutor
import java.util.concurrent.TimeUnit

/**
 * Auto-fill wiring: every routed chat line is matched against the configured rules, the main
 * inventory is counted, and each due refill sends `/gfs <id> <need>` after the configured delay.
 *
 * A lock serialises handling of one line (duplicate delivery must not double-send). Inventory reads
 * are guarded: any failure logs and skips the rules for that message, never escaping the chat bus.
 */
object AutofillFeature {

    /** A duplicate delivery of the same line inside this window is handled once. */
    private const val DUPLICATE_WINDOW_MS = 500L

    private val logger = LoggerFactory.getLogger(AutofillFeature::class.java)

    private val handlingLock = Any()

    /** Text → monotonic timestamp of its last handling, pruned on every handled line. */
    private val recentTexts = HashMap<String, Long>()

    private val scheduler = ScheduledThreadPoolExecutor(1) { runnable ->
        Thread(runnable, "dsd-autofill").apply { isDaemon = true }
    }

    fun init(config: ConfigStore, chatBus: ChatBus) {
        chatBus.subscribe { routed -> handle(config, routed.text) }
        Dsd.logger.info("[DSD] auto-fill enabled")
    }

    private fun handle(config: ConfigStore, chatText: String) {
        synchronized(handlingLock) {
            val settings = config.config.autofill
            val matched = settings.rules.filter { rule ->
                TriggerMatcher.matches(rule, chatText, settings.matchMode)
            }
            if (matched.isEmpty()) return
            if (isDuplicateDelivery(chatText.trim(), Clock.SYSTEM.nowMillis())) return

            val counts = runCatching { McInventory.counts(matched.map { it.itemId }) }
                .getOrElse { error ->
                    logger.warn("[DSD] auto-fill inventory read failed; skipping this message", error)
                    return
                }

            val refills = AutofillPlanner.plan(matched, counts)
            if (refills.isEmpty()) return

            val delayMs = settings.commandDelayMs.coerceAtLeast(0).toLong()
            refills.forEachIndexed { index, refill ->
                val delay = index.toLong() * delayMs
                if (delay <= 0L) {
                    sendRefill(refill)
                } else {
                    runCatching {
                        scheduler.schedule({ sendRefill(refill) }, delay, TimeUnit.MILLISECONDS)
                    }.onFailure { logger.error("[DSD] auto-fill could not schedule a refill", it) }
                }
            }
        }
    }

    /**
     * The lock only serialises handlers; a duplicate delivery is two *sequential* invocations, so
     * track recently seen lines. Repeated lines after the window still trigger again (DSD).
     */
    private fun isDuplicateDelivery(text: String, now: Long): Boolean {
        recentTexts.entries.removeIf { now - it.value >= DUPLICATE_WINDOW_MS }
        val last = recentTexts[text]
        if (last != null && now - last < DUPLICATE_WINDOW_MS) return true
        recentTexts[text] = now
        return false
    }

    private fun sendRefill(refill: Refill) {
        runCatching {
            Dsd.mc.execute {
                runCatching {
                    McChat.sendCommand("gfs ${refill.itemId} ${refill.need}")
                    McChat.line(refillLine(refill))
                }.onFailure { logger.error("[DSD] auto-fill could not send a refill", it) }
            }
        }.onFailure { logger.error("[DSD] auto-fill could not run on the client thread", it) }
    }

    /** `DSD (AutoFill)> <ID>: <current>/<target>, gfs <ID> <need>` */
    private fun refillLine(refill: Refill): RichText = RichText.of(
        Span("DSD", TextStyle(color = TextColor.AQUA)),
        Span(" (AutoFill)", TextStyle(color = TextColor.GRAY)),
        Span("> ", TextStyle(color = TextColor.AQUA)),
        Span("${refill.itemId}: ", TextStyle(color = TextColor.YELLOW)),
        Span("${refill.current}/${refill.target}", TextStyle(color = TextColor.WHITE)),
        Span(", gfs ", TextStyle(color = TextColor.GRAY)),
        Span("${refill.itemId} ${refill.need}", TextStyle(color = TextColor.AQUA)),
    )
}
