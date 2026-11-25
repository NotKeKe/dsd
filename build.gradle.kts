import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    id("net.fabricmc.fabric-loom")
    kotlin("jvm")
}

group = property("maven_group") as String
version = property("mod_version") as String

base {
    archivesName.set(property("archives_base_name") as String)
}

repositories {
    mavenCentral()
    maven("https://maven.isxander.dev/releases") { name = "Xander Maven" }
    maven("https://maven.terraformersmc.com/") { name = "TerraformersMC" }
    maven("https://api.modrinth.com/maven") { name = "Modrinth" }
}

dependencies {
    // Minecraft 26.1+ ships unobfuscated, so there is intentionally no `mappings(...)` dependency.
    minecraft("com.mojang:minecraft:${property("minecraft_version")}")
    implementation("net.fabricmc:fabric-loader:${property("loader_version")}")
    implementation("net.fabricmc:fabric-language-kotlin:${property("fabric_kotlin_version")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("fabric_api_version")}")

    // Optional integrations: soft dependencies, never bundled. Users install them separately.
    compileOnly("dev.isxander:yet-another-config-lib:${property("yacl_version")}")
    compileOnly("com.terraformersmc:modmenu:${property("modmenu_version")}")

    // Dev runtime only, so `runClient` can exercise the settings UI (not shipped in the jar).
    runtimeOnly("maven.modrinth:yacl:${property("yacl_version")}")

    testImplementation(platform("org.junit:junit-bom:5.11.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

loom {
    runConfigs.named("client") { generateRunConfig.set(true) }
}

// Only these properties are interpolated into fabric.mod.json.
val templateProps = mapOf(
    "mod_id" to property("mod_id").toString(),
    "mod_name" to property("mod_name").toString(),
    "mod_description" to property("mod_description").toString(),
    "mod_version" to property("mod_version").toString(),
    "loader_version" to property("loader_version").toString(),
    "fabric_api_version" to property("fabric_api_version").toString(),
    "fabric_kotlin_version" to property("fabric_kotlin_version").toString(),
    "minecraft_version_range" to property("minecraft_version_range").toString(),
)

tasks {
    processResources {
        filesMatching("fabric.mod.json") {
            expand(templateProps)
        }
        inputs.properties(templateProps)
    }

    compileKotlin {
        compilerOptions {
            jvmTarget = JvmTarget.JVM_25
        }
    }

    compileJava {
        sourceCompatibility = "25"
        targetCompatibility = "25"
        options.encoding = "UTF-8"
    }

    test {
        useJUnitPlatform()
        testLogging {
            events("passed", "failed", "skipped")
            exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        }
    }
}

java {
    toolchain {
        languageVersion.set(JavaLanguageVersion.of(25))
    }
    withSourcesJar()
}
