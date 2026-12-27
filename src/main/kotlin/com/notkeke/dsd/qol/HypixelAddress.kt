package com.notkeke.dsd.qol

/**
 * Recognises the official Hypixel host without touching Minecraft.
 *
 * The lag alert is an automatic party-chat message, so it must stay completely silent on every
 * other server (and in singleplayer, where the address is absent). Only `hypixel.net` and its
 * subdomains qualify; lookalike suffixes such as `not-hypixel.net` do not.
 */
object HypixelAddress {

    fun isHypixel(serverAddress: String?): Boolean {
        val raw = serverAddress?.trim()?.lowercase() ?: return false
        if (raw.isEmpty()) return false

        val authority = raw.substringAfter("://", raw).substringBefore('/')
        val host = authority.substringBefore(':').trimEnd('.')
        return host == "hypixel.net" || host.endsWith(".hypixel.net")
    }
}
