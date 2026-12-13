plugins {
    alias(libs.plugins.kotlinJvm)
    alias(libs.plugins.vanniktech.mavenPublish)
}

// The family's group, so same-named parts of different families stay distinct projects.
group = "com.oddlyclever.wayfinder"
version = libs.versions.versionName.get()
// The artifactId, not the project's name `headless`, names the Kotlin module and the KLIB, so they stay unique among a
// consumer's libraries.
base.archivesName = "wayfinder-headless"

// Map images on a server: one call from coordinates to WebP or PNG bytes. JVM only, deliberately: it exists to bundle
// Skia's native libraries for the platforms servers run on, which only the JVM loads. Devices use wayfinder-frame.
kotlin {
    jvmToolchain(libs.versions.javaVersion.get().toInt())
}

dependencies {
    api(project(":wayfinder:frame"))
    // api: renderMapImage takes a VectorStyle, and MapStyles is where a caller gets one.
    api(project(":wayfinder:vector"))
    implementation(project(":wayfinder:raster"))
    implementation(libs.kotlinx.coroutines.core)

    // Skia's native library is loaded at runtime from whichever of these matches the machine.
    runtimeOnly(libs.skiko.runtime.linux.x64)
    runtimeOnly(libs.skiko.runtime.linux.arm64)
    runtimeOnly(libs.skiko.runtime.macos.arm64)
    runtimeOnly(libs.skiko.runtime.macos.x64)

    testImplementation(kotlin("test-junit"))
    testImplementation(libs.kotlinx.coroutines.test)
}

// Ships this library's agent skill in the sources jar, where a consumer's tooling reads it. The full type name matters:
// the Kotlin plugin's kotlinSourcesJar writes the same file as sourcesJar, and it is not the plain `Jar` of a build script.
tasks.withType<org.gradle.jvm.tasks.Jar>()
    .matching { it.name == "sourcesJar" || it.name.endsWith("SourcesJar") }
    .configureEach {
        from("src/main/skills") {
            include("*/SKILL.md", "*/references/**", "*/assets/**")
            into("skills")
        }
    }

mavenPublishing {
    // No remote repository is configured: publishing goes to mavenLocal only. Signed only where a key is configured,
    // which nothing does yet, so the artifacts are unsigned.
    val hasSigningKey = project.hasProperty("signingInMemoryKey") ||
            project.hasProperty("signingInMemoryKeyId") ||
            project.hasProperty("signing.gnupg.keyName")
    if (hasSigningKey && !project.hasProperty("skip-signing")) {
        signAllPublications()
    }

    coordinates(group.toString(), "wayfinder-headless", version.toString())

    pom {
        name = "wayfinder-headless"
        description = "Map images on a server, JVM only: coordinates in, WebP or PNG out, with Skia's native libraries for Linux and macOS bundled."
        inceptionYear = "2026"
        url = "https://github.com/oddlyclever/capabilities"
        licenses {
            license {
                name = "The Apache License, Version 2.0"
                url = "https://www.apache.org/licenses/LICENSE-2.0"
                distribution = "https://www.apache.org/licenses/LICENSE-2.0.txt"
            }
        }
        developers {
            developer {
                id = "bpappin"
                name = "bpappin"
                url = "https://github.com/bpappin"
            }
        }
        scm {
            url = "https://github.com/oddlyclever/capabilities"
            connection = "scm:git:https://github.com/oddlyclever/capabilities.git"
            developerConnection = "scm:git:ssh://git@github.com/oddlyclever/capabilities.git"
        }
    }
}
