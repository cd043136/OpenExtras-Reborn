import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Plugin versions: Fabric Loom 1.19.7 (non-remapping, for unobfuscated 26.x) and Kotlin 2.5.0,
// which must match fabric_kotlin_version in gradle.properties.
plugins {
    id("net.fabricmc.fabric-loom") version "1.19.7"
    kotlin("jvm") version "2.5.0"
}

val modId = property("mod_id") as String
version = property("mod_version") as String
group = property("maven_group") as String

base {
    archivesName = modId
}

repositories {
    // Loom adds Mojang's and Fabric's repositories itself.
}

dependencies {
    minecraft("com.mojang:minecraft:${property("minecraft_version")}")
    implementation("net.fabricmc:fabric-loader:${property("loader_version")}")
    implementation("net.fabricmc.fabric-api:fabric-api:${property("fabric_api_version")}")
    implementation("net.fabricmc:fabric-language-kotlin:${property("fabric_kotlin_version")}")
    // Burrow guess solver (BOBYQA) and matrices, as OpenExtras used. Apache-2.0, bundled.
    include(implementation("org.apache.commons:commons-math3:3.6.1")!!)
}

loom {
    accessWidenerPath = file("src/main/resources/openextras-reborn.classtweaker")
    mods {
        register(modId) {
            sourceSet(sourceSets.main.get())
        }
    }
}

java {
    withSourcesJar()
    sourceCompatibility = JavaVersion.VERSION_25
    targetCompatibility = JavaVersion.VERSION_25
}

tasks.withType<JavaCompile>().configureEach {
    options.release = 25
    options.encoding = "UTF-8"
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_25
    }
}

// LGPL-3.0 builds on the GPL-3.0, so the jar carries both texts.
tasks.jar {
    val suffix = modId
    from(files("LICENSE", "COPYING")) {
        rename { "${it}_$suffix" }
    }
}

tasks.processResources {
    val props = mapOf("version" to project.version)
    inputs.properties(props)
    filesMatching("fabric.mod.json") {
        expand(props)
    }
}

// Renders the code-drawn textures to PNGs (no Minecraft needed) for side-by-side checks.
val preview: SourceSet by sourceSets.creating {
    compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().output + sourceSets.main.get().runtimeClasspath
}

tasks.register<JavaExec>("previewTextures") {
    group = "verification"
    description = "Writes the code-drawn textures to scratch/preview as PNG files."
    classpath = preview.runtimeClasspath
    mainClass = "dev.cd.openextras_reborn.common.render.PreviewTexturesKt"
    args(layout.projectDirectory.dir("scratch/preview").asFile.path)
}
