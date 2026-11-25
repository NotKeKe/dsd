package com.notkeke.dsd.core.config

import org.slf4j.LoggerFactory
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption

/**
 * Loads and persists [DsdConfig].
 *
 * * missing file -> in-memory defaults (nothing is written until the user changes something),
 * * unreadable file -> the broken file is kept as `config.json.bak` and defaults are used,
 * * writes go through a temp file plus an atomic move so a crash cannot truncate the config,
 * * failures are reported (log + `false`) rather than thrown into an event handler.
 */
class ConfigStore(private val file: Path) {

    private val logger = LoggerFactory.getLogger(ConfigStore::class.java)

    var config: DsdConfig = DsdConfig()
        private set

    var isDirty: Boolean = false
        private set

    fun load(): DsdConfig {
        config = readOrRecover()
        isDirty = false
        return config
    }

    /** Mutates the live config and marks it for persistence. */
    fun update(block: (DsdConfig) -> Unit) {
        block(config)
        isDirty = true
    }

    fun markDirty() {
        isDirty = true
    }

    fun flushIfDirty(): Boolean = if (!isDirty) false else saveNow()

    fun saveNow(): Boolean {
        val temp = file.resolveSibling("${file.fileName}.tmp")
        return runCatching {
            file.parent?.let(Files::createDirectories)
            Files.writeString(temp, ConfigCodec.encode(config))
            try {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING)
            }
            isDirty = false
            true
        }.getOrElse { error ->
            logger.warn("[DSD] failed to save config to {}: {}", file, error.toString())
            runCatching { Files.deleteIfExists(temp) }
            false
        }
    }

    private fun readOrRecover(): DsdConfig {
        if (!Files.exists(file)) return DsdConfig()

        val raw = runCatching { Files.readString(file) }.getOrElse { error ->
            logger.warn("[DSD] failed to read config {}: {}", file, error.toString())
            return DsdConfig()
        }

        if (!ConfigCodec.isReadable(raw)) {
            backupBrokenFile()
            return DsdConfig()
        }

        return runCatching { ConfigCodec.decode(raw) }.getOrElse { error ->
            logger.warn("[DSD] failed to parse config {}: {}", file, error.toString())
            backupBrokenFile()
            DsdConfig()
        }
    }

    private fun backupBrokenFile() {
        val backup = file.resolveSibling("${file.fileName}.bak")
        runCatching { Files.move(file, backup, StandardCopyOption.REPLACE_EXISTING) }
            .onSuccess { logger.warn("[DSD] broken config preserved at {}", backup) }
            .onFailure { logger.warn("[DSD] could not preserve broken config: {}", it.toString()) }
    }
}
