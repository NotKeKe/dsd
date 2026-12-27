package com.notkeke.dsd.ui

import com.notkeke.dsd.core.config.DsdConfig
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * Guards the "everything is English and keyed" rule: every label, description and enum value the
 * pure model refers to must exist in `assets/dsd/lang/en_us.json`.
 */
class SettingsLangTest {

    private val langKeys: Set<String> = run {
        val path = generateSequence(Path.of("").toAbsolutePath()) { it.parent }
            .map { root -> root.resolve("src/main/resources/assets/dsd/lang/en_us.json") }
            .firstOrNull(Files::exists)
            ?: error("en_us.json not found from the test working directory")
        val text = Files.readString(path)
        Regex("\"([a-z0-9_.]+)\"\\s*:").findAll(text).map { it.groupValues[1] }.toSet()
    }

    @Test
    fun `every settings label and description has an english string`() {
        val categories = SettingsModel.categories(DsdConfig())
        val keys = buildList {
            categories.forEach { category ->
                add(category.titleKey)
                category.groups.forEach { group ->
                    add(group.titleKey)
                    group.descriptionKey?.let { add(it) }
                }
            }
            categories.flatMap { it.options + it.groups.flatMap { group -> group.options } }.forEach { spec ->
                add(spec.labelKey)
                spec.descriptionKey?.let { add(it) }
            }
        }

        assertEquals(emptyList<String>(), keys.filterNot { it in langKeys }.distinct())
    }

    @Test
    fun `every enum value has an english label`() {
        val keys = SettingsModel.categories(DsdConfig())
            .flatMap { it.options + it.groups.flatMap { group -> group.options } }
            .filterIsInstance<EnumOptionSpec>()
            .flatMap { spec -> spec.values.map { SettingsModel.enumLabelKey(it) } }

        assertEquals(emptyList<String>(), keys.filterNot { it in langKeys }.distinct())
    }

    @Test
    fun `the choice page has its own strings`() {
        listOf("dsd.choice.current", "dsd.button.cancel").forEach { key ->
            assertTrue(key in langKeys, "missing language entry: $key")
        }
    }

    @Test
    fun `the removed announce setting has no leftover language entry`() {
        assertFalse(langKeys.any { it.contains("announce") })
    }
}
