package com.notkeke.dsd.core.chat

/** Structured chat events the features react to. */
sealed interface ChatEvent {

    /** `Party Finder > <name> joined the dungeon group! (<Class> Level <n>)` */
    data class PartyFinderJoin(
        val playerName: String,
        val dungeonClass: String,
        val level: Int,
    ) : ChatEvent

    /** `You have teleported to <name>!` */
    data class TeleportedTo(val playerName: String) : ChatEvent
}

/**
 * One normalised chat line plus the event it produced (at most one, mirroring DSD where the first
 * matching pattern wins). The text is always available for listener-style features such as auto-fill.
 */
data class RoutedChat(val text: String, val events: List<ChatEvent>) {
    val event: ChatEvent? get() = events.firstOrNull()
}

class ChatRouter {

    private class Rule(val regex: Regex, val build: (MatchResult) -> ChatEvent)

    private val rules: List<Rule> = listOf(
        Rule(
            // Both DSD's strict form and Odin's rank-tolerant form are accepted.
            Regex("""^Party Finder > (?:\[[^\]]{1,7}] ?)?(\w{1,16}) joined the dungeon group! \((\w+) Level (\d+)\)$"""),
        ) { match ->
            ChatEvent.PartyFinderJoin(
                playerName = match.groupValues[1],
                dungeonClass = match.groupValues[2],
                level = match.groupValues[3].toInt(),
            )
        },
        Rule(Regex("""^You have teleported to (\w{1,16})!$""")) { match ->
            ChatEvent.TeleportedTo(match.groupValues[1])
        },
    )

    /** Returns `null` for blank lines. */
    fun route(rawLine: String): RoutedChat? {
        val text = ChatNormalizer.chatContent(rawLine) ?: return null
        val event = rules.firstNotNullOfOrNull { rule ->
            rule.regex.find(text)?.let(rule.build)
        }
        return RoutedChat(text, listOfNotNull(event))
    }
}
