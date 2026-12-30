# Changelog

Every module is released together, at one version, so one entry covers them all. A change that breaks source compatibility says so in its entry, with what to do about it.

The format follows [Keep a Changelog](https://keepachangelog.com/en/1.1.0/). Versions are 0.x: until 1.0, a minor release may change a public API, and its entry says how.

## [Unreleased]

## [0.0.11] - 2026-12-30

### Fixed

- **`wallet`**: `CredentialManagerWallet` answers `Failed` for a request that is empty or not a JSON object. It threw Credential Manager's `IllegalArgumentException`, though every outcome is meant to be a `WalletResult`.

- **`wayfinder`, `wayfinder-cache`**: the documented example of a cached `TileClient` returns null for a response that is not a success. The one before it kept whatever body came back, so an error page could be stored as a tile and served from the cache from then on; code copied from it should add the same check. The modules themselves are unchanged.

### Changed

- **Agent skills:** every module's skill but `media-image`'s is corrected or reorganized, with changes that compile unchanged but behave differently listed first.

### Removed

- **`kewah`** is now a part of [kgit](https://github.com/oddlyclever/kgit), the only library that used it. **Source-incompatible:** the dependency `com.oddlyclever.kewah:kewah` becomes `com.oddlyclever.kgit:kgit-ewah`, imports from `com.oddlyclever.kewah` become `com.oddlyclever.kgit.ewah`, and `KewahException` becomes `EwahException`. Nothing else in it changed.

## [0.0.10] - 2026-12-13

### Added

- **`kewah`**, `com.oddlyclever.kewah:kewah`: EWAH compressed bitmaps in common Kotlin, a port of [JavaEWAH](https://github.com/lemire/javaewah) that reads and writes the same bytes, which are also those of git's `.bitmap` pack index. `EwahBitmap` combines compressed sets with `and`, `or`, `xor` and `andNot`, many at once or lazily over cursors, and counts without building the result; `MutableBitSet` is an uncompressed, growable bitset; and `com.oddlyclever.kewah.javaewah` has JavaEWAH's own names, for code ported from Java. It depends on the standard library alone, and builds for every standard target and for macOS, Linux and Windows. A composite build substitutes it with `substitute(module("com.oddlyclever.kewah:kewah")).using(project(":kewah"))`.

- **`addressinput`**, `com.oddlyclever.addressinput:addressinput`: a port of Google's [libaddressinput](https://github.com/google/libaddressinput). `FormatInterpreter` gives each country's address fields in its order and lays out an address for an envelope, and `StandardAddressVerifier` checks one, its postal code included. The formats are bundled; provinces and postal-code rules are fetched from Google's public address data service through the app's own HTTP client, an `AddressHttpClient`. It has no UI, and builds for every standard target and for macOS, Linux and Windows. A composite build substitutes it with `substitute(module("com.oddlyclever.addressinput:addressinput")).using(project(":addressinput"))`.

- **`addressinput-compose`**, `com.oddlyclever.addressinput:addressinput-compose`: `AddressInputForm`, a Material 3 address form over `addressinput` that shows the chosen country's fields and checks them as they change, with its labels, messages, hidden fields and shown problems as parameters. It builds for every standard target and for macOS. A composite build substitutes it with `substitute(module("com.oddlyclever.addressinput:addressinput-compose")).using(project(":addressinput:compose"))`.

- **`composables`**: on native macOS, `NSWindow.drawUnderTitleBar(titleBarHeight)` draws the window's content under a transparent title bar, with no title and the window buttons kept, and gives back the title-bar double-click the content would otherwise take: it fills the screen the window is on and puts it back, minimizes, or does nothing, as the person chose in Desktop & Dock. `TitleBarAction`, `titleBarAction` and `zoomed` are the same choices for any other window.

- **`media-webp`**: `ByteArray.decodeWebp()` decodes a still WebP (lossy, lossless, alpha, or metadata-carrying) to straight-alpha `RgbaPixels` on all Kotlin/Native targets (`iosArm64`, `iosSimulatorArm64`, `macosArm64`, `linuxX64`, `linuxArm64`, `mingwX64`) using the vendored `libwebp` already compiled into the static library, throwing `WebpException` on invalid, truncated, or animated bytes.

- **`wallet`**, `com.oddlyclever.wallet:wallet`: asks the platform's wallet for a digital credential in the W3C Digital Credentials request format, and hands back its response untouched. `CredentialManagerWallet` asks Credential Manager on Android, `BrowserWallet` the Digital Credentials API on JS and wasmJs, and `UnsupportedWallet` answers everywhere else. Every outcome is a `WalletResult`: `Shared` with the response, `Declined`, `NoCredential`, `NotSupported` with an `UnsupportedReason`, or `Failed`. It depends on nothing but the standard library and, on Android, `androidx.credentials:credentials` 1.6.0. It has not been tried against a real wallet yet, on a device or in a browser. A composite build substitutes it with `substitute(module("com.oddlyclever.wallet:wallet")).using(project(":wallet"))`.

- **`composables`**: `Modifier.horizontalResizeCursor()` and `Modifier.verticalResizeCursor()` show the resize pointer while the mouse is over an element, for the divider between columns or split panes. They work on the JVM and native macOS, and change nothing on Android, iOS or the web.

- **`composables`**: `TextShimmer` and `Modifier.shimmer` sweep a soft band of colour across text, or anything else drawn, the way an agent's "Thinking…" line shows work under way. With nothing set, `TextShimmer` is the muted look, its text at half colour brought back to full as the band crosses; a list of colours gives a colour shimmer whose passes take each colour in turn. `ShimmerMotion` chooses a one-way `Sweep` or a back-and-forth `Bounce`, and the band follows the layout direction. Only drawing changes as it moves, so it recomposes nothing. While it runs, `TextShimmer` is an indeterminate progress bar to accessibility services.

- **`composables`**: `GlassSurface` is frosted glass for a surface floating over content that scrolls beneath it: the content behind is marked with `Modifier.glassBackdrop`, and the glass shows the part under it blurred and tinted, with its own content on top. `rememberGlassBackdrop` makes the handle both share, `GlassDefaults` holds the blur and tint strength used otherwise, and `LocalBackdropBlur` set to false draws it solid, for Android before version 12, which cannot blur.

- **`composables`**: `VoiceIndicator` is a small drawn sign that a microphone is live, for the inside of a button or beside one. Given a loudness level from 0 to 1 it rests almost still in silence and moves with the voice, rising quickly and falling slowly; given `null` it moves by itself, for when an app has no measure of the sound. `VoicePattern` chooses what it draws: a `Wave` line pinned at both ends, `Bars`, `Dots`, `Rings` or a `Breathing` circle. It draws in one colour and nothing else, carries no semantics, and takes `animated = false` for an app that honours reduced motion. In a quiet room the `Wave` rolls slowly, one period across, unless `rollsWhenQuiet = false`; `PulseRing`, a separate piece, draws a ring that spreads from a round button's edge and fades, the other sign of a live microphone in silence.

- **Native desktop targets,** for command-line tools and desktop apps built without a JVM. `h3spatial`, `jsonlogic`, `media-webp`, `media-image` and `platform` build for `macosArm64`, `linuxX64`, `linuxArm64` and `mingwX64`; `composables` for `macosArm64` only. `h3spatial` and `media-webp` link the same vendored H3 and libwebp there as on iOS. `media-image` on macOS shares iOS's ImageIO code, which now writes JPEG and PNG with ImageIO rather than UIKit, on iOS too. On Linux and Windows, which have no image codec of their own, it bundles [stb](https://github.com/nothings/stb) to decode JPEG, PNG and a GIF's first frame and to encode JPEG and PNG, decodes WebP with media-webp's `decodeWebp`, and downsizes and stands photos upright in its own common code; nothing is needed on the machine. HEIC and animated WebP fail there as `DecodeFailed`. `wayfinder-cache` builds for all four. The other wayfinder modules gain none yet: macOS has not been added to them, and Compose UI does not build for Linux or Windows. There is no `macosX64`, which Kotlin is retiring.

### Changed

- **Every module's Maven group is its family's,** `com.oddlyclever.<family>`, in place of the shared `com.oddlyclever`; no artifactId changed. `com.oddlyclever:media-webp` becomes `com.oddlyclever.media:media-webp`, `com.oddlyclever:wayfinder-raster` becomes `com.oddlyclever.wayfinder:wayfinder-raster`, and a module in no family is a family of one: `com.oddlyclever.platform:platform`, `com.oddlyclever.h3spatial:h3spatial`, `com.oddlyclever.jsonlogic:jsonlogic`, `com.oddlyclever.composables:composables`. Inside a build Gradle tells projects apart by group and name, and a nested project's name is only its leaf, so two families' parts of one name under one group would be taken for one project. **Source-incompatible:** every dependency names the new group, and so does every `dependencySubstitution` line of a composite build, `substitute(module("com.oddlyclever.media:media-webp")).using(project(":media:webp"))`. Each module's agent skill is renamed after its full coordinate, `com-oddlyclever-media-media-webp` where it was `com-oddlyclever-media-webp`.

- **The media and wayfinder modules are grouped by family,** each family in a folder of its own: `media/webp` and `media/image`, and `wayfinder/` holding `wayfinder`'s own code beside `raster`, `vector`, `frame`, `geojson`, `cache` and `headless`. Their Gradle project paths follow the folders, `:media:webp` and `:wayfinder:raster`, while their artifactIds and packages stay as they were: `media-webp`, `com.oddlyclever.media.webp`. **Source-incompatible for a composite build:** a `dependencySubstitution` line names the new path, `using(project(":media:webp"))` where it was `using(project(":media-webp"))`.

- **`sundries-compose` is renamed `composables`,** after what it holds. **Source-incompatible:** the dependency `com.oddlyclever:sundries-compose` becomes `com.oddlyclever.composables:composables`, and imports from `com.oddlyclever.sundries` and `com.oddlyclever.sundries.text` become `com.oddlyclever.composables` and `com.oddlyclever.composables.text`. No declaration changed. Its package now follows the module's name, as every other module's does.

- **`wayfinder`, `wayfinder-geojson`**: built on aughtone-types 4.3.0, up from 4.2.0, and format-readable 4.4.0, up from 4.3.0; `wayfinder-geojson` reads GeoJSON with kotlinx.serialization 1.13.0, up from 1.12.0.

- **Kotlin 2.5.0, Compose Multiplatform 1.13.0, Android Gradle Plugin 9.5.3 and Gradle 9.9.3,** up from Kotlin 2.4.21, Compose 1.12.2, AGP 9.5.0 and Gradle 9.8.0, and every module compiles against Android 37.2. An app that uses `composables` or a wayfinder module moves to Compose 1.13, which compiles against Android 37.1 or later; minSdk stays 24.

- **`wayfinder`** names Compose itself, at 1.13.0, where it took it through map-view, which brings 1.12.2.

- **`wayfinder-frame`, `wayfinder-headless`**: drawing a map frame installs Compose's Skia graphics and text first. Since Compose 1.13 only a window installs them, so without this a frame drawn on a server, in a background job or before any window opens fails with "No Compose UI graphics implementation is registered". Android needs nothing.

- **Skiko 0.156.1,** up from 0.150.2, the version Compose Multiplatform 1.13.0 brings. A server using `wayfinder-headless`, `wayfinder-frame` or `media-webp` that adds its own `skiko-awt-runtime` artifact moves it to 0.156.1 too.

- **map-view 0.5.0,** up from 0.3.0, from [mapview-mobile](https://github.com/coderwise/mapview-mobile), the repository it has moved to, which publishes it to Maven Central under the same coordinates, `com.coderwise.libs:map-view` and its siblings. Nothing beside this checkout is needed to build it, or to include it in an app as a composite build. map-view's own API only grows, with `MapCameraState.zoomRange`, but a double-tap now zooms in by one level from where the map is, where it went to the next whole level.

## [0.0.9] - 2026-11-15

### Added

- **`media-image`**: `compressImage` and `compressImageWithFallback` take an encoded image as a `ByteArray` as well as a location, with the same parameters, results and failures; a failure from bytes names its source `"<bytes>"`. `ImageProcessor.readSource(uri)` returns the bytes at a location, from exactly the locations `compressImage` reads. `imageKindOf(bytes)` tells an SVG, an animated GIF, a GIF, WebP, PNG or JPEG from its bytes without decoding it, as an `ImageKind` with the content type to store it under, so an image that converting would rasterize or flatten to one frame can be kept as it is.

## [0.0.8] - 2026-11-10

### Added

- **`wayfinder-geojson`**: a `GeoJsonLayer` that takes a `GeoFeatureCollection`, for a collection the app built or parsed itself, drawn with no text in between; and `parseGeoJson`, which throws with the reason a document does not parse.
- **`wayfinder-headless`**: `renderMapImage` takes `maxZoom`, how close the camera may fit, 17 by default. It is separate from `zoomRange`, which now only limits the tile levels requested.

### Fixed

- **`wayfinder-headless`**: a static image of a short route fills the frame. The camera used to stop at the last level of `zoomRange`, 14 by default, so a route under about a kilometre sat small in the middle of the image; it now fits as close as `maxZoom` and magnifies the deepest tiles past `zoomRange`, which keeps vector tiles sharp and softens raster ones. A single point still shows the streets around it, and long routes frame as before.

### Changed

- **`wayfinder`, `wayfinder-geojson`**: built on aughtone-types 4.2.0, up from 4.1.0, and format-readable 4.3.0, up from 4.2.1.
- **`wayfinder-geojson`**: GeoJSON is aughtone-types' model, and the module no longer depends on map-view-geojson, which it drew through. The drawing and hit-testing are a copy of map-view-geojson 0.3.0 and draw the same. **Source-incompatible:** `FeatureCollection`, `Feature` and `Geometry` from `com.coderwise.libs.mapview.geojson` become `GeoFeatureCollection`, `GeoFeature` and the `GeoGeometry` types from `io.github.aughtone.types.geo`, whose positions are `[longitude, latitude]` lists; `GeoJsonStyle` moves to `com.oddlyclever.wayfinder.geojson`; map-view's `GeoJson(data)` composable becomes `GeoJsonLayer(data)`; and `onFeatureClick` gets a `GeoFeature`, whose properties are a `JsonObject` read with `stringProperty`, `intProperty` and their siblings. Parsing follows RFC 7946 more strictly: a line of one position, or a polygon ring that is not closed or has fewer than four positions, fails the document, which then draws nothing.

## [0.0.7] - 2026-11-04

### Added

- **`sundries-compose`**, a new module: the Compose parts every app ends up writing for itself. `TextCopy` is text that copies itself when tapped, with a tick when copied and a warning when refused, one labelled button to a screen reader, and on the web a fallback for pages served over plain http, where browsers have no clipboard API; `rememberCopier` gives the same copying to an app's own controls. With it come conditional modifiers, optional test tags, colour and size conversions, window-size checks, glowing text and `rawStringResource`, which reads a raw text file with the app's own resource reader. Its package is `com.oddlyclever.sundries`.
- **`wayfinder-cache`**, a new module: a tile cache in front of the app's `TileClient`, with a size-bounded store on disk or in memory and the modes `CacheFirst`, `NetworkFirst`, `OfflineOnly` and `NoCache`. It is map-view's map-view-cache 0.3.0, which map-view is dropping, moved into `com.oddlyclever.wayfinder.cache`; code written against map-view-cache changes its imports, and builds tile URLs with `TileSource.url` in place of the dropped `tileUrl`.
- **`wayfinder`**: the map's ornaments speak the device's language: what each control is called to a screen reader, and the compass tape's points, in every language aughtone-types defines but Inuktitut, chosen by aughtone's `Locale.current`, and English for any other language. `MapOrnamentLabels`, on `MapOrnaments.labels` and as a parameter of `MapCompassTape` and `OrientationToggle`, replaces any of those words with the app's own; every field is null unless set.
- **Every module ships an agent skill:** an [Agent Skill](https://agentskills.io/specification) named `com-oddlyclever-<module>`, for the coding agents of projects that depend on it, saying what the module is for, how it is meant to be called, and the mistakes that compile. It is published inside every sources jar, at `commonMain/skills/com-oddlyclever-<module>/`; `wayfinder-headless`, a JVM module, has it at `skills/com-oddlyclever-wayfinder-headless/`.

### Fixed

- **`wayfinder-headless`**: `renderMapImage`'s `style` can be passed. The module now exposes `wayfinder-vector`, so `MapStyles` and `VectorStyle` resolve; before, passing `style` failed to compile unless the app also depended on `wayfinder-vector`.
- **`wayfinder-vector`, `wayfinder-raster`**: `vectorBasemap` and `rasterBasemap` layers made from equal arguments are equal, so a layer made inside a composable keeps its tiles across recompositions instead of fetching them all again. The `TileClient` is compared by identity, so it still has to be made once.
- **`wayfinder-geojson`**: a `RemoteGeoJsonLayer` whose `load` throws draws nothing, as one that returns null does, instead of crashing the app.
- **`wayfinder`**: `rememberWayfinderMapState` is saved with the screen's instance state, so a rotation keeps the camera and the orientation. `WayfinderMapState.Saver` is public, for a state kept elsewhere.
- **`h3spatial`**: the KDoc of `h3ToPolygon` and `cellsToGeoJson` no longer says a pentagon has five vertices, which holds at even resolutions only.

### Changed

- **Documentation:** every module's full documentation is now in its section of the knowledge base, `docs/knowledge/<module>/`, mirrored to the repository's wiki: each feature in detail, platform notes, deployment, troubleshooting and the decisions behind it. A module's README keeps install, a first use and links to those pages.
- **`jsonlogic`**: its agent skill is now an [Agent Skill](https://agentskills.io/specification) named `com-oddlyclever-jsonlogic`, shipped in every sources jar at `commonMain/skills/com-oddlyclever-jsonlogic/`. The old `META-INF/ai-skills/` file in the JVM jar is gone.
- **`wayfinder`**: the map's ornaments are wayfinder's own and it no longer depends on map-view-controls, which map-view plans to stop publishing. They are a copy of map-view-controls 0.3.0 and look and behave the same. **Source-incompatible:** `ScaleUnits` moves to `com.oddlyclever.wayfinder`, so `import com.coderwise.libs.mapview.controls.ScaleUnits` becomes `import com.oddlyclever.wayfinder.ScaleUnits`. An app that called map-view-controls itself, such as `ZoomButtons`, `CompassTape` or `turnTo`, was getting it through wayfinder and now has to depend on `com.coderwise.libs:map-view-controls:0.3.0` directly, or use `MapOrnaments`, `MapCompassTape` and `OrientationToggle`.
- **`wayfinder`**: the scale bar writes its distance in the device's locale, with that locale's digit grouping and decimal separator, through aughtone's `format-readable`, which wayfinder now depends on, with `aughtone-types`. In English a bar of a thousand feet now reads `1,000 ft`, and a bar shorter than a metre is in millimetres.
- **Continuous integration:** the tests run on GitHub's hosted macOS runner, in place of a self-hosted Mac.
- **Building from source:** the Kotlin compiler gets 6 GB in `gradle.properties`, up from 3 GB, which ran out of memory linking the wayfinder modules' JS and Wasm test bundles.

## [0.0.6] - 2026-11-01

### Added

- **`jsonlogic`**: a clean-room [JSONLogic](https://jsonlogic.com) rule evaluator in pure common Kotlin, with no dependencies beyond the standard library. Rules and data are plain maps, lists and values, so the caller chooses how JSON becomes them, and a rule gives the same result on every target.

## [0.0.5] - 2026-10-29

No changes to the libraries: the tests moved to a self-hosted Mac.

## [0.0.4] - 2026-10-26

Tagged here and, like 0.0.3, not yet published to Maven Central.

### Added

- **`wayfinder`**: `MapCompassTape`, `OrientationToggle` and `OrientationIcon` are public, so a screen can place the compass tape and the orientation toggle in its own layout, or draw its own button around the icon. `MapCompassTape` takes the tape's background, for a screen that draws it on a plate of its own. The map's own ornaments draw the same composables, so nothing changes for a map that keeps them.

## [0.0.3] - 2026-10-26

The first release, as `com.oddlyclever:<module>:0.0.3`. It is tagged here but not yet published to Maven Central, so until it is, these coordinates resolve from a composite build or `mavenLocal` only.

### Added

- **`wayfinder`**: maps for Compose Multiplatform on map-view. `WayfinderMap` with its state, markers that cluster when they cover each other, polylines, a compass, scale bar, zoom buttons and an orientation toggle, camera limits, recorded tracks and the user's position.
- **`wayfinder-vector`**: vector basemaps in light and dark styles that name places, roads, water, rivers, peaks and points of interest, and vector tiles drawn to images on devices whose GPU cannot draw their paths.
- **`wayfinder-raster`**: raster basemaps, decoded off the main thread and faded in as they arrive.
- **`wayfinder-geojson`**: GeoJSON on a wayfinder map, from text or a URL.
- **`wayfinder-frame`**: map frames, a map drawn at one camera position and size without a composition, as an image, a painter that scales like a vector image, or a `MapFrame` in a layout, with names and a track over it; PNG or WebP.
- **`wayfinder-headless`**: map images on a server in one call, WebP or PNG. JVM only: it bundles Skia's native libraries for Linux and macOS.
- **`h3spatial`**: Uber's H3 hexagonal grid behind one `String`-cell API, with the same answers on every target.
- **`media-image`**: images downsized and encoded for an upload or a file, as WebP, JPEG or PNG, stood upright, keeping their location and capture time when asked.
- **`media-webp`**: WebP encoding, lossy or lossless, with GPS position and capture time in the file, and libwebp built in on Android and iOS.
- **`platform`**: on Android, the application context and the activity in front, captured once at start-up; and `OsFamily` everywhere.

### Requirements

- **Targets:** JVM, Android, iOS (arm64 and the arm64 simulator), JS and wasmJs in the browser. `wayfinder-headless` is JVM only.
- **JVM:** Java 21.
- **Android:** API level 24 or later. An app that calls one of these modules' inline functions compiles with `jvmTarget` 21.
- **Built with:** Kotlin 2.4.21, Compose Multiplatform 1.12.2 (Skiko 0.150.2) and map-view 0.3.0.

[Unreleased]: https://github.com/oddlyclever/capabilities/compare/v0.0.11...develop
[0.0.11]: https://github.com/oddlyclever/capabilities/releases/tag/v0.0.11
[0.0.10]: https://github.com/oddlyclever/capabilities/releases/tag/v0.0.10
[0.0.9]: https://github.com/oddlyclever/capabilities/releases/tag/v0.0.9
[0.0.8]: https://github.com/oddlyclever/capabilities/releases/tag/v0.0.8
[0.0.7]: https://github.com/oddlyclever/capabilities/releases/tag/v0.0.7
[0.0.6]: https://github.com/oddlyclever/capabilities/releases/tag/v0.0.6
[0.0.5]: https://github.com/oddlyclever/capabilities/releases/tag/v0.0.5
[0.0.4]: https://github.com/oddlyclever/capabilities/releases/tag/v0.0.4
[0.0.3]: https://github.com/oddlyclever/capabilities/releases/tag/v0.0.3
