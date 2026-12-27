package com.notkeke.dsd.mc.mixin

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * The single approved mixin (`docs/spec/leap.md` §3, `AGENTS.md` §1) must be wired into the built mod,
 * not merely compiled: Fabric only loads the mixin configs listed by `fabric.mod.json`, and a config
 * that names a class which is not on the classpath fails at startup.
 *
 * Everything is read from the runtime classpath, so this sees the `processResources` output (where the
 * `${...}` placeholders are already expanded) and the compiled classes — no Minecraft bootstrap.
 */
class MixinConfigTest {

    private fun resource(path: String): String {
        val url = javaClass.getResource(path)
        assertNotNull(url, "missing classpath resource $path")
        return url!!.readText()
    }

    private fun JsonObject.array(name: String): JsonArray {
        val array = getAsJsonArray(name)
        assertNotNull(array, "expected \"$name\" to be an array")
        return array!!
    }

    private fun JsonObject.string(name: String): String {
        val element = get(name)
        assertNotNull(element, "expected \"$name\" to be present")
        return element!!.asString
    }

    @Test
    fun `fabric mod metadata loads the mixin config`() {
        val root = JsonParser.parseString(resource("/fabric.mod.json")).asJsonObject

        // Other mods' `fabric.mod.json` can shadow ours on the classpath (Fabric API ships one too);
        // checking the id here names the problem instead of producing a confusing mixins mismatch.
        assertEquals("dsd", root.string("id"), "read the wrong fabric.mod.json from the classpath")

        val listed = root.array("mixins").map { it.asString }

        assertTrue("dsd.mixins.json" in listed, "fabric.mod.json mixins = $listed")
    }

    @Test
    fun `the mixin config requires the approved client mixins`() {
        val root = JsonParser.parseString(resource("/dsd.mixins.json")).asJsonObject

        assertTrue(root.get("required")?.asBoolean == true, "dsd.mixins.json must set required=true")
        assertEquals("com.notkeke.dsd.mc.mixin", root.string("package"))
        assertEquals("JAVA_25", root.string("compatibilityLevel"))
        val clientMixins = root.array("client").map { it.asString }
        assertTrue("LeapMenuScreenMixin" in clientMixins)
        assertTrue("LagDetectorTimePacketMixin" in clientMixins)
        assertEquals(
            setOf("LeapMenuScreenMixin", "LagDetectorTimePacketMixin"),
            clientMixins.toSet(),
            "only the two approved client mixins may be registered",
        )

        // Minecraft 26.1+ is unobfuscated, so we deliberately ship no refmap.
        assertFalse(root.has("refmap"), "dsd.mixins.json must not declare a refmap")
    }

    @Test
    fun `the leap screen mixin is compiled onto the classpath`() {
        assertNotNull(
            javaClass.getResource("/com/notkeke/dsd/mc/mixin/LeapMenuScreenMixin.class"),
            "LeapMenuScreenMixin.class is not compiled onto the classpath",
        )
    }

    @Test
    fun `the lag detector time packet mixin is compiled onto the classpath`() {
        assertNotNull(
            javaClass.getResource("/com/notkeke/dsd/mc/mixin/LagDetectorTimePacketMixin.class"),
            "LagDetectorTimePacketMixin.class is not compiled onto the classpath",
        )
    }
}
