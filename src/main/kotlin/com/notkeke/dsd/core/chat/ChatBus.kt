package com.notkeke.dsd.core.chat

import org.slf4j.LoggerFactory
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Fan-out of normalised chat lines to feature subscribers.
 *
 * DSD's dispatcher ran every hook on its own thread and let one failure kill only that hook; this
 * keeps the "one bad listener cannot break the others" guarantee, on the client thread.
 */
class ChatBus(private val router: ChatRouter = ChatRouter()) {

    private val logger = LoggerFactory.getLogger(ChatBus::class.java)

    private val subscribers = CopyOnWriteArrayList<(RoutedChat) -> Unit>()

    fun subscribe(listener: (RoutedChat) -> Unit): AutoCloseable {
        subscribers += listener
        return AutoCloseable { subscribers.remove(listener) }
    }

    fun publish(rawLine: String) {
        val routed = router.route(rawLine) ?: return
        for (subscriber in subscribers) {
            runCatching { subscriber(routed) }
                .onFailure { logger.error("[DSD] chat subscriber failed", it) }
        }
    }
}
