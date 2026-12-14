# Capabilities

Independent, composable Kotlin Multiplatform libraries, one capability each: maps, spatial indexing, image and WebP encoding, postal addresses, compressed bitmaps, and the platform plumbing they share. Each is a small library you depend on, not code you copy, and none knows anything about the app that uses it.

Every module's coordinates are `com.oddlyclever.<family>:<artifactId>`: a family's group, and an artifactId that names the family first, such as `com.oddlyclever.media:media-webp` or `com.oddlyclever.wayfinder:wayfinder-raster`. A module in no family is a family of one, `com.oddlyclever.platform:platform`. Every module builds for the same targets:

**JVM · Android · iOS (arm64, simulator) · JS (browser) · wasmJs (browser)**

A module that cannot support one of these says which and why, in its own README and in the module list below.

Some modules also build for native desktop, for command-line tools and desktop apps built without a JVM: **macOS (arm64)**, and where nothing they depend on stands in the way, **Linux (x64, arm64)** and **Windows (x64)**. There is no macOS x64 build, because Kotlin is retiring that target. Each module's README lists its own targets:

| Module | macOS | Linux | Windows |
|---|---|---|---|
| `addressinput`, `h3spatial`, `jsonlogic`, `kewah`, `media-webp`, `platform` | yes | yes | yes |
| `media-image` | yes | yes | yes |
| `addressinput-compose`, `composables` | yes | no: Compose UI does not build for it | no: same |
| `wayfinder-cache` | yes | yes | yes |
| `wayfinder` and every other `wayfinder-*` module | not yet | no: Compose UI does not build for it | no: same |
| `wallet` | no: no wallet there it can ask | no: same | no: same |

## Modules

| Module | What it does |
|---|---|
| [`h3spatial`](h3spatial) | Uber's H3 hexagonal grid behind one `String`-cell API: indexing, traversal, hierarchy and GeoJSON, with the same answers on every target. |
| [`wayfinder`](wayfinder) | Maps for Compose Multiplatform on [map-view](https://github.com/coderwise/mapview-mobile): the map, its state, markers, polylines, controls, recorded tracks and the user's position. The root of the wayfinder family. |
| [`wayfinder-vector`](wayfinder/vector) | Light and dark styles for map-view's vector tiles, and vector tiles drawn to images on GPUs that cannot draw their paths. |
| [`wayfinder-raster`](wayfinder/raster) | Raster basemaps for wayfinder: decoded off the main thread, and faded in as they arrive. |
| [`wayfinder-geojson`](wayfinder/geojson) | GeoJSON on a wayfinder map, from text, a URL or aughtone-types' GeoJSON model. |
| [`wayfinder-cache`](wayfinder/cache) | A tile cache in front of the app's own tile client, on disk or in memory, with cache-first, network-first and offline modes. Compose-free, so a server can use it too. |
| [`wayfinder-frame`](wayfinder/frame) | Map frames: a map at one camera position and size, drawn without a composition to an image or to a painter that scales like a vector image; PNG or WebP. |
| [`wayfinder-headless`](wayfinder/headless) | Map images on a server in one call, WebP or PNG. **JVM only**: it bundles Skia's native libraries for servers. |
| [`jsonlogic`](jsonlogic) | A clean-room [JSONLogic](https://jsonlogic.com) rule evaluator in pure common Kotlin: one rule, the same result on every target. |
| [`kewah`](kewah) | EWAH compressed bitmaps in common Kotlin: large sets of small integers, combined without unpacking them, with the bytes JavaEWAH and git write. A port of [JavaEWAH](https://github.com/lemire/javaewah). |
| [`addressinput`](addressinput) | Each country's address fields, order and labels, its postal-code rules, and the verification and formatting of an address against them. A port of Google's [libaddressinput](https://github.com/google/libaddressinput), with no UI, so a server can use it. |
| [`addressinput-compose`](addressinput/compose) | A Material 3 address form over `addressinput`: the fields the chosen country uses, checked as they change, with its labels and messages as parameters. |
| [`platform`](platform) | What must exist once in a process: on Android, the application context and the activity in front, captured at start-up so no library has to ask for them; and `OsFamily`. |
| [`media-image`](media/image) | Images downsized and encoded for an upload or a file, as WebP, JPEG or PNG, with the same call on every target. |
| [`media-webp`](media/webp) | WebP encoding, lossy or lossless, with GPS position and capture time in the file; the same call on every target, with libwebp built in on Android, iOS and native desktop. On iOS and native desktop it also decodes a still WebP. |
| [`composables`](composables) | The Compose parts every app ends up writing for itself: `TextCopy`, text that copies itself, with the web fallback for plain http; glowing and shimmering text, frosted glass, a live-microphone indicator, resize cursors and a Mac title bar the content is drawn under; modifier and test-tag helpers, colour and size conversions, and window-size checks. |
| [`wallet`](wallet) | Asks the platform's wallet for a digital credential in the W3C Digital Credentials request format, and hands back its response untouched: Credential Manager on Android, the Digital Credentials API in a browser. Dependency-free but for Credential Manager. |

## How the modules are shaped

- **A capability is mechanism, not policy.** It provides the ability, such as asking for a permission, holding a token or reporting a crash. What to ask for, when, and what to show the user stay with the app.
- **Vendors sit behind a neutral core.** Where a capability needs a third-party backend, the core module owns the interface, and a `-<backend>` module supplies one implementation. The app chooses a backend in its own wiring, and nothing upstream of that names the vendor.
- **Classes construct directly.** Some modules ship a Koin module where it saves real wiring across platforms, but a dependency-injection container is never the only way to get an instance. Each module's README says whether Koin is required or optional.
- **The public API is a released surface.** It widens before it narrows and deprecates before it deletes. A source-incompatible change is called out in the [changelog](CHANGELOG.md).

## Using a module

**Releases are not published to Maven Central yet.** Each release is tagged here and has a GitHub release, but deploying to Central is turned off until it is set up deliberately, so the coordinates below don't resolve from Central. Until then, build the modules from source: include this repository as a composite build (below), or `publishToMavenLocal`. Once published, a module is one dependency:

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("com.oddlyclever.example:example:0.0.10")
        }
    }
}
```

Every module in a release carries the same version, and the [changelog](CHANGELOG.md) says what each release changed.

What a consuming app needs:

- **On the JVM, Java 21.** Every module's JVM classes are Java 21.
- **On Android, API level 24 or later**, and an app that calls one of the modules' inline functions compiles with `jvmTarget` 21.
- **On iOS**, arm64 devices or the arm64 simulator.
- **On the web**, a browser: the JS and wasmJs targets are built for it, not for Node.js.
- **On native desktop**, macOS 12 or later on Apple silicon, or Linux with glibc 2.19 or later on x64 (2.25 on arm64), the same as Kotlin/Native's own.

To work on a module alongside an app, include this repository as a **composite build**, which picks up local edits with no publish step. In the consuming project's `settings.gradle.kts`:

```kotlin
includeBuild("../capabilities") {
    name = "capabilities"
    dependencySubstitution {
        substitute(module("com.oddlyclever.example:example")).using(project(":example"))
        substitute(module("com.oddlyclever.media:media-webp")).using(project(":media:webp"))
        // one line per module the app uses
    }
}
```

Each module needs its line. Gradle substitutes automatically only where a project's group and name match the coordinates, and a part's project name is its leaf: `:media:webp` is `com.oddlyclever.media:webp` to Gradle, never `media-webp`. The app keeps depending on the same coordinates, and Gradle builds them from your checkout.

To try a local change without a composite build, publish it to your local Maven repository with `./gradlew :example:publishToMavenLocal`.

## Building

```bash
./gradlew check
```

`check` compiles every target and runs every module's tests. A single module is `./gradlew :<path>:check`, such as `:platform:check` or `:media:webp:check`: a family of modules shares a folder, and its project path follows the folder.

The toolchain is Kotlin 2.5.0, Compose Multiplatform 1.13.0, Android Gradle Plugin 9.5.3 and Gradle 9.9.3, compiling against Android 37.2. Gradle provisions the JDK 21 it runs on. Every module builds and targets Java 21, set once by `javaVersion` in `gradle/libs.versions.toml`. Building the iOS and macOS targets needs a Mac with Xcode. A Mac also builds the Linux and Windows targets, but runs only the macOS tests natively; the Linux test executables run in a Linux container.

## License

Apache License 2.0; see [LICENSE](LICENSE) and [NOTICE](NOTICE). A module derived from third-party work names its origin in its own README; `media-webp` carries libwebp, under its own BSD licence, `media-image` carries stb, public domain or MIT, and `addressinput` and `kewah` are ports of Apache-2.0 libraries, each with its own `LICENSE` and `NOTICE`.

Maintained by [@bpappin](https://github.com/bpappin).
