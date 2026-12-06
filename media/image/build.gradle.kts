import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinNativeTarget

plugins {
    alias(libs.plugins.kotlinMultiplatform)
    alias(libs.plugins.multiplatformLibrary)
    alias(libs.plugins.vanniktech.mavenPublish)
}

// The family's group, so same-named parts of different families stay distinct projects.
group = "com.oddlyclever.media"
version = libs.versions.versionName.get()
// The artifactId, not the project's name `image`, names the Kotlin module and the KLIB, so they stay unique among a
// consumer's libraries.
base.archivesName = "media-image"

// Images downsized and encoded for an upload or a file: WebP through media-webp on every target, JPEG and PNG through
// each platform's own encoder. On Android the application context comes from :platform.
kotlin {
    jvmToolchain(libs.versions.javaVersion.get().toInt())

    jvm()

    android {
        namespace = "${project.group}.image"
        compileSdk {
            version = release(libs.versions.android.compileSdk.get().toInt()) {
                minorApiLevel = libs.versions.android.compileSdkMinor.get().toInt()
            }
        }
        minSdk = libs.versions.android.minSdk.get().toInt()

        compilerOptions {
            jvmTarget.set(JvmTarget.fromTarget(libs.versions.javaVersion.get()))
        }


        // No host test: decoding and media-webp's encoder need a device. The common tests run there instead.
        withDeviceTestBuilder {
            sourceSetTreeName = "test"
        }.configure {
            instrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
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

    // Native macOS, for command-line tools and desktop apps built without a JVM. It shares iOS's code in appleMain,
    // which is ImageIO and Core Graphics only. No macosX64: Kotlin is retiring it.
    macosArm64()

    // Native Linux and Windows, which have no image codec in the operating system, so one is bundled: stb decodes JPEG,
    // PNG and GIF and encodes JPEG and PNG, through a bridge native/build-natives.sh builds into libstb.a for each
    // target with Kotlin/Native's own toolchains. WebP goes through media-webp's libwebp, as on every native target.
    fun KotlinNativeTarget.stbCInterop() {
        compilations.getByName("main").cinterops.create("stb") {
            defFile(project.file("src/nativeInterop/cinterop/stb/stb.def"))
            includeDirs(project.file("src/nativeInterop/cinterop/stb/headers"))
            // libstb.a is prebuilt per target and committed, like media-webp's libwebp.a.
            extraOpts("-libraryPath", project.file("src/nativeInterop/cinterop/stb/libs/$targetName").absolutePath)
        }
    }
    linuxX64 { stbCInterop() }
    linuxArm64 { stbCInterop() }
    mingwX64 { stbCInterop() }

    sourceSets {
        commonMain {
            dependencies {
                implementation(project(":media:webp"))
                implementation(libs.kotlinx.coroutines.core)
            }
        }
        androidMain {
            dependencies {
                // The application context, so ImageProcessor() needs none passed in.
                implementation(project(":platform"))
                // A photo's orientation, location and capture time, from JPEG, PNG, WebP and HEIC.
                implementation(libs.androidx.exifinterface)
            }
        }
        jvmMain {
            dependencies {
                // Decoding, resizing, and JPEG and PNG encoding.
                implementation(libs.skiko)
            }
        }
        webMain {
            dependencies {
                // The DOM: <img> to decode and <canvas> to resize and encode.
                implementation(libs.kotlinx.browser)
            }
        }
        commonTest {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.kotlinx.coroutines.test)
            }
        }
        getByName("androidDeviceTest") {
            dependencies {
                implementation(libs.kotlin.test)
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.androidx.test.ext.junit)
                implementation(libs.androidx.test.runner)
            }
        }
        // Skia, which the web tests wait for before encoding WebP.
        webTest {
            dependencies {
                implementation(libs.skiko)
            }
        }
        // Skia's native library for this machine, which decoding and encoding need on the JVM.
        jvmTest {
            dependencies {
                val os = System.getProperty("os.name").lowercase()
                val arm = System.getProperty("os.arch").let { it == "aarch64" || it == "arm64" }
                implementation(
                    when {
                        os.contains("mac") && arm -> libs.skiko.runtime.macos.arm64
                        os.contains("mac") -> libs.skiko.runtime.macos.x64
                        arm -> libs.skiko.runtime.linux.arm64
                        else -> libs.skiko.runtime.linux.x64
                    }
                )
            }
        }
    }
}

// Skia's WebAssembly, which the web tests load. A Compose app's build unpacks it with the app; this module uses Skia
// without Compose, so its tests unpack it themselves, as test resources. Nothing published carries it.
// Skiko publishes it as a variant of its own JS artifact, chosen by the skiko-runtime usage; the JS and the wasmJs
// variant carry the same files, so one serves both test targets.
val skikoWasmRuntime: Configuration = configurations.create("skikoWasmRuntime") {
    isCanBeConsumed = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage::class.java, "skiko-runtime"))
        attribute(KotlinPlatformType.attribute, KotlinPlatformType.js)
    }
}
dependencies {
    skikoWasmRuntime(libs.skiko)
}
val unpackSkikoWasm = tasks.register<Sync>("unpackSkikoWasm") {
    from({ skikoWasmRuntime.map { zipTree(it) } })
    include("*.mjs", "*.wasm")
    into(layout.buildDirectory.dir("skiko-wasm"))
}
kotlin.sourceSets {
    getByName("jsTest").resources.srcDir(unpackSkikoWasm)
    getByName("wasmJsTest").resources.srcDir(unpackSkikoWasm)
}

// Ships this library's agent skill in every sources jar, where a consumer's tooling reads it.
// The Linux and Windows klibs embed libstb.a, which is stb in object form, taken under the MIT licence, whose notice
// must travel with it. A klib cannot carry extra files, so it goes into META-INF of every jar this module publishes, including the
// sources jar beside each klib. org.gradle.jvm.tasks.Jar, not the build-script default Jar: the Kotlin plugin registers
// its sources jars as the base type, which the default (a subclass) would not match.
tasks.withType<org.gradle.jvm.tasks.Jar>().configureEach {
    metaInf {
        from(layout.projectDirectory.file("native/stb/LICENSE")) { rename { "LICENSE.stb" } }
    }
}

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

    coordinates(group.toString(), "media-image", version.toString())

    pom {
        name = "media-image"
        description = "Images downsized and encoded for an upload or a file, as WebP, JPEG or PNG, the same call on every target."
        inceptionYear = "2026"
        url = "https://github.com/oddlyclever/capabilities"
        licenses {
            license {
                name = "The Apache License, Version 2.0"
                url = "https://www.apache.org/licenses/LICENSE-2.0"
                distribution = "https://www.apache.org/licenses/LICENSE-2.0.txt"
            }
            license {
                name = "stb: The MIT License"
                url = "https://github.com/nothings/stb/blob/master/LICENSE"
                distribution = "repo"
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
