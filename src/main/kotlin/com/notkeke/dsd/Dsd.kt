package com.notkeke.dsd

import net.fabricmc.loader.api.FabricLoader
import net.minecraft.client.Minecraft
import org.slf4j.Logger
import org.slf4j.LoggerFactory
import java.nio.file.Path

/**
 * Process-wide constants and lazy accessors.
 *
 * Nothing here touches the Minecraft client state at class-initialization time, so this object is
 * safe to reference from unit tests.
 */
object Dsd {
    const val ID: String = "dsd"
    const val NAME: String = "DSD"

    val logger: Logger = LoggerFactory.getLogger(NAME)

    /** Minecraft client. Never call this from unit tests. */
    val mc: Minecraft
        get() = Minecraft.getInstance()

    /** `config/dsd/` inside the game directory. */
    val configDir: Path
        get() = FabricLoader.getInstance().configDir.resolve(ID)
}
