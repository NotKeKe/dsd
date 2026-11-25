package com.notkeke.dsd.leap

import com.notkeke.dsd.core.chat.ChatNormalizer

/**
 * Tracks the Hypixel party from party-related chat lines.
 *
 * Ported from Odin's `PartyUtils` (BSD-3-Clause) — see NOTICE. Odin parses the same lines in an
 * event handler bound to the Minecraft client; here the rules are a pure class so they can be driven
 * by the [com.notkeke.dsd.core.chat.ChatBus] and tested without the game.
 *
 * The tracker is intentionally forgiving: an unknown line changes nothing, a repeated join is
 * idempotent, and removing an absent member is a no-op.
 *
 * @param localName the client's own player name, used by the lines that name "you" implicitly
 *   (`You have joined …'s party!`, the party-finder queue). May be `null` before login.
 */
class PartyTracker(private val localName: () -> String? = { null }) {

    private val memberList = mutableListOf<String>()

    /** Current party members; the party leader is included, as on Hypixel. */
    val members: List<String>
        get() = memberList.toList()

    /** Name of the current party leader, `null` when unknown or not in a party. */
    var partyLeader: String? = null
        private set

    var isInParty: Boolean = false
        private set

    /**
     * Feeds one chat line through the party rule list.
     *
     * Formatting codes and the legacy `[CHAT]` marker are stripped first, so callers may pass raw
     * chat as well as already-normalised text.
     */
    fun onChat(line: String) {
        val text = ChatNormalizer.normalize(line)
        if (text.isEmpty()) return

        joinedOther.find(text)?.let { return addMember(it.groupValues[2]) }

        joinedSelf.find(text)?.let { match ->
            val leader = match.groupValues[2]
            addMember(leader)
            partyLeader = leader
            localName()?.let(::addMember)
            return
        }

        leftParty.find(text)?.let { return removeMember(it.groupValues[2]) }
        kickedParty.find(text)?.let { return removeMember(it.groupValues[2]) }
        kickedOffline.find(text)?.let { return removeMember(it.groupValues[2]) }
        kickedDisconnected.find(text)?.let { return removeMember(it.groupValues[2]) }

        transferBy.find(text)?.let { match ->
            addMember(match.groupValues[2])
            addMember(match.groupValues[4])
            partyLeader = match.groupValues[2]
            return
        }

        transferLeave.find(text)?.let { match ->
            addMember(match.groupValues[2])
            partyLeader = match.groupValues[2]
            removeMember(match.groupValues[4])
            return
        }

        leaderDisconnected.find(text)?.let {
            partyLeader = it.groupValues[2]
            return
        }

        leaderRejoined.find(text)?.let {
            addMember(it.groupValues[2])
            partyLeader = it.groupValues[2]
            return
        }

        partyChat.find(text)?.let { return addMember(it.groupValues[2]) }

        partyInvite.find(text)?.let { match ->
            val inviter = match.groupValues[2]
            addMember(inviter)
            if (partyLeader == null) partyLeader = inviter
            return
        }

        queuedInFinder.find(text)?.let {
            val self = localName() ?: return
            addMember(self)
            if (partyLeader == null) partyLeader = self
            return
        }

        if (DISBAND_PATTERNS.any { it.containsMatchIn(text) }) return disband()

        membersList.find(text)?.let { match ->
            val isLeaderLine = match.groupValues[1] == "Leader"
            for (segment in match.groupValues[2].split('\u25cf')) {
                val name = memberName(segment) ?: continue
                addMember(name)
                if (isLeaderLine) partyLeader = name
            }
            return
        }

        partyWith.find(text)?.let { match ->
            for (segment in match.groupValues[1].split(',')) {
                memberName(segment)?.let(::addMember)
            }
            return
        }

        kuudraJoin.find(text)?.let { return addMember(it.groupValues[2]) }
        dungeonJoin.find(text)?.let { return addMember(it.groupValues[1]) }
    }

    /** `true` when [localName] is the recorded party leader (case-insensitive). */
    fun isLeader(localName: String): Boolean =
        partyLeader?.equals(localName, ignoreCase = true) == true

    /** Forgets the whole party state (used when leaving a world). */
    fun reset() = disband()

    private fun addMember(playerName: String) {
        if (playerName.isEmpty()) return
        isInParty = true
        if (playerName !in memberList) memberList += playerName
    }

    private fun removeMember(playerName: String) {
        if (!memberList.remove(playerName)) return
        if (memberList.isEmpty()) disband()
    }

    private fun disband() {
        memberList.clear()
        partyLeader = null
        isInParty = false
    }

    /** Extracts the name from `[RANK] Name`; `null` for an empty segment. */
    private fun memberName(segment: String): String? =
        memberFormat.find(segment.trim())?.groupValues?.get(2)?.takeIf { it.isNotEmpty() }

    private companion object {
        // Odin's PartyUtils patterns, BSD-3-Clause — see NOTICE. Group indices are kept identical.
        val joinedSelf = Regex("""^You have joined ((?:\[[^]]*?])? ?)?(\w{1,16})'s? party!${'$'}""")
        val joinedOther = Regex("""^((?:\[[^]]*?])? ?)?(\w{1,16}) joined the party\.${'$'}""")
        val leftParty = Regex("""^((?:\[[^]]*?])? ?)?(\w{1,16}) has left the party\.${'$'}""")
        val kickedParty = Regex("""^((?:\[[^]]*?])? ?)?(\w{1,16}) has been removed from the party\.${'$'}""")
        val kickedOffline = Regex("""^Kicked ((?:\[[^]]*?])? ?)?(\w{1,16}) because they were offline\.${'$'}""")
        val kickedDisconnected =
            Regex("""^((?:\[[^]]*?])? ?)?(\w{1,16}) was removed from your party because they disconnected\.${'$'}""")
        val transferLeave =
            Regex("""^The party was transferred to ((?:\[[^]]*?])? ?)?(\w{1,16}) because ((?:\[[^]]*?])? ?)?(\w{1,16}) left${'$'}""")
        val transferBy =
            Regex("""^The party was transferred to ((?:\[[^]]*?])? ?)?(\w{1,16}) by ((?:\[[^]]*?])? ?)?(\w{1,16})${'$'}""")
        val partyChat = Regex("""^Party > ((?:\[[^]]*?])? ?)?(\w{1,16}): (.+)${'$'}""")
        val partyInvite =
            Regex("""^((?:\[[^]]*?])? ?)?(\w{1,16}) invited ((?:\[[^]]*?])? ?)?(\w{1,16}) to the party! They have 60 seconds to accept\.${'$'}""")
        val leaderDisconnected =
            Regex("""^The party leader, ((?:\[[^]]*?])? ?)?(\w{1,16}) has disconnected, they have 5 minutes to rejoin before the party is disbanded\.${'$'}""")
        val leaderRejoined = Regex("""^The party leader ((?:\[[^]]*?])? ?)?(\w{1,16}) has rejoined\.${'$'}""")
        val memberFormat = Regex("""^((?:\[[^]]*?])? ?)?(\w{1,16})${'$'}""")
        val partyWith = Regex("""^You'll be partying with: (.+)${'$'}""")

        val queuedInFinder = Regex("""^Party Finder > Your party has been queued in the dungeon finder!${'$'}""")
        val dungeonJoin = Regex("""^Party Finder > (\w{1,16}) joined the dungeon group! \((\w+) Level (\d+)\)${'$'}""")
        val kuudraJoin =
            Regex("""^Party Finder > ((?:\[[^]]*?])? ?)?(\w{1,16}) joined the group! \(Combat Level (\d+)\)${'$'}""")
        val membersList = Regex("""^Party (Leader|Moderators|Members): (.+)${'$'}""")

        val DISBAND_PATTERNS = listOf(
            Regex("""^((?:\[[^]]*?])? ?)?(\w{1,16}) has disbanded the party!${'$'}"""),
            Regex("""^You have been kicked from the party by ((?:\[[^]]*?])? ?)?(\w{1,16})${'$'}"""),
            Regex("""^The party was disbanded because all invites expired and the party was empty\.${'$'}"""),
            Regex("""^The party was disbanded because the party leader disconnected\.${'$'}"""),
            Regex("""^You left the party\.${'$'}"""),
            Regex("""^You are not currently in a party\.${'$'}"""),
        )
    }
}
