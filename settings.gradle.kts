// Not `capabilities`: a consumer that includes this build often has a `:capabilities` project of its own, and
// IntelliJ names modules after the root project.
rootProject.name = "Capabilities"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

// No mavenLocal(): everything must resolve from public repositories, so a build that passes here passes for anyone.
pluginManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google {
            mavenContent {
                includeGroupAndSubgroups("androidx")
                includeGroupAndSubgroups("com.android")
                includeGroupAndSubgroups("com.google")
            }
        }
        mavenCentral()
    }
}

// map-view, which the wayfinder modules build on, built from a sibling checkout of github.com/coderwise/mapview-mobile
// until it publishes from that repository. A checkout of it beside this one is required to build. The versions in
// gradle/libs.versions.toml still name the artifacts, but this build replaces them whatever their version.
includeBuild("../mapview-mobile") {
    name = "mapview-mobile"
    dependencySubstitution {
        substitute(module("com.coderwise.libs:map-view")).using(project(":map-view"))
        substitute(module("com.coderwise.libs:map-view-core")).using(project(":map-view-core"))
        substitute(module("com.coderwise.libs:map-view-tiles")).using(project(":map-view-tiles"))
        substitute(module("com.coderwise.libs:map-view-tiles-raster")).using(project(":map-view-tiles-raster"))
        substitute(module("com.coderwise.libs:map-view-tiles-vector")).using(project(":map-view-tiles-vector"))
    }
}

// One `include(...)` per module, each a standalone Kotlin Multiplatform library. A family is one folder, one Maven group,
// one subtree and one package root: `:media:webp`, in `media/webp/`, is `com.oddlyclever.media:media-webp`, its artifactId
// the path with its colons as dashes. A module in no family is a family of one, `com.oddlyclever.platform:platform`. A
// module that drops a standard target says which, and why, beside its line.

// wayfinder: maps on map-view, with tracks and the user's position. The base every :wayfinder:<part> builds on, so it
// keeps its own code beside the folders of its parts.
include(":wayfinder")
include(":wayfinder:raster")
include(":wayfinder:vector")
include(":wayfinder:frame")
include(":wayfinder:geojson")
// A tile cache for the app's TileClient, in memory or on disk. Compose-free, so a server can use it too.
include(":wayfinder:cache")
// JVM only: wayfinder-headless bundles Skia native libraries for servers. Devices use wayfinder-frame.
include(":wayfinder:headless")

// WebP encoding with metadata, on every target.
include(":media:webp")
// Images downsized and encoded for an upload or a file.
include(":media:image")

// The application context and the activity in front, captured once at process start; and OsFamily.
include(":platform")

// Uber H3 hexagonal grid indexing behind one String-cell API, on every standard target.
include(":h3spatial")
include(":jsonlogic")

// The Compose parts apps keep writing for themselves, TextCopy among them.
include(":composables")

// Asks the platform's wallet for a digital credential: Credential Manager on Android, the Digital Credentials API in a
// browser. Dependency-free but for Credential Manager, so anything can take it.
include(":wallet")
