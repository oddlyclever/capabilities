import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.multiplatformLibrary)
    alias(libs.plugins.composeMultiplatform)
    alias(libs.plugins.composeCompiler)
    alias(libs.plugins.vanniktech.mavenPublish)
}

// The family's group, so same-named parts of different families stay distinct projects.
group = "com.oddlyclever.addressinput"
version = libs.versions.versionName.get()
// The artifactId, not the project's name `compose`, names the Kotlin module and the KLIB, so they stay unique among a
// consumer's libraries.
base.archivesName = "addressinput-compose"

// A Material 3 address form over `:addressinput`: the fields a country uses, in its order and with its
// labels, verified as they change. The formats and rules live in the Compose-free `:addressinput`, so a
// server can format and verify an address without a UI framework on its classpath.
kotlin {
    jvmToolchain(libs.versions.javaVersion.get().toInt())

    jvm()

    android {
        namespace = "${project.group}.compose"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget.set(JvmTarget.fromTarget(libs.versions.javaVersion.get()))
        }
    }

    // binaries.executable() on both web targets: since Compose 1.12 a browser test that has Skiko on its classpath
    // must be bundled by webpack to load it, and the build refuses to run without one (CMP-4906). Nothing published
    // changes — the klibs and Gradle metadata are identical with and without it.
    js {
        browser()
        binaries.executable()
    }

    @OptIn(ExperimentalWasmDsl::class)
    wasmJs {
        browser()
        binaries.executable()
    }

    iosArm64()
    iosSimulatorArm64()

    // Native macOS, for a desktop app built without a JVM. No Linux or Windows: Compose UI does not build for them. No
    // macosX64: Kotlin is retiring it.
    macosArm64()

    sourceSets {
        commonMain {
            dependencies {
                // api: AddressData, AddressField and FormOptions are in the form's signature.
                api(project(":addressinput"))
                // The form is Material 3 text fields and menus, themed from the consumer's MaterialTheme.
                implementation(libs.compose.runtime)
                implementation(libs.compose.foundation)
                implementation(libs.compose.material3)
            }
        }
        commonTest {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.kotlinx.coroutines.test)
            }
        }
    }
}

// The family is derived from libaddressinput, so the Apache License and its NOTICE travel with every jar it publishes,
// including the sources jar beside each klib, since a klib cannot carry extra files.
// org.gradle.jvm.tasks.Jar, not the build-script default Jar: the Kotlin plugin registers its sources jars as the base
// type, which the default (a subclass) would not match.
tasks.withType<org.gradle.jvm.tasks.Jar>().configureEach {
    metaInf {
        from(layout.projectDirectory.file("../LICENSE"))
        from(layout.projectDirectory.file("../NOTICE"))
    }
}

// Ships this library's agent skill in every sources jar, where a consumer's tooling reads it.
tasks.withType<Zip>()
    .matching { it.name == "sourcesJar" || it.name.endsWith("SourcesJar") }
    .configureEach {
        from("src/commonMain/skills") {
            include("*/SKILL.md", "*/references/**", "*/assets/**")
            into("commonMain/skills")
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

    coordinates(group.toString(), "addressinput-compose", version.toString())

    pom {
        name = "addressinput-compose"
        description = "A Compose Multiplatform Material 3 address form over addressinput: the fields, order and labels each country uses, verified as they change."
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
