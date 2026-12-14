# composables

The Compose Multiplatform parts every app ends up writing for itself: text that copies itself when tapped, modifier and test-tag helpers, colour and size conversions, window-size checks, text effects, frosted glass, a live-microphone indicator, resize cursors, and raw text files read with the app's own resources.

**Targets:** JVM · Android · iOS (arm64, simulator) · JS · wasmJs · macOS (arm64), where Compose's support is still experimental. Not Linux or Windows, which Compose UI does not build for. `exposeTestTagsAsResourceIds` is Android only.

**Package:** `com.oddlyclever.composables`, with text components in `com.oddlyclever.composables.text`. Until 0.0.10 the module was `sundries-compose`, in `com.oddlyclever.sundries`; code written for it changes its dependency and its imports, and nothing else.

## Install

```kotlin
implementation("com.oddlyclever.composables:composables:0.0.10")
```

There is nothing to set up and no dependency-injection container.

## Use

```kotlin
// Text that copies itself: a copy icon at its end, a tick once copied, a warning when the platform refuses.
TextCopy(
    text = "Ada Lovelace · @ada",
    copies = "@ada",
    strings = CopyStrings(copy = "Copy the handle", copied = "Copied the handle"),
)

// The same copying for a control of the app's own.
val copier = rememberCopier()
Button(onClick = { copier.copy(orderId) }) {
    Text(if (copier.state == CopyState.Copied) "Copied" else "Copy order number")
}

// Tags a component for UI tests only where the screen gave it one.
Modifier.testTagIfNotNull(testTag, "title")

// One link of a modifier chain, on a condition.
Modifier.addIf(enabled) { clickable(onClick = onOpen) }

// Work under way: the band sweeps across the text, muted by default, or rotating through the app's colours.
TextShimmer("Thinking for 9s")
TextShimmer("Thinking", colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary))

// A live microphone: a wave line that lies almost flat in silence and moves with the voice. With no level, it moves by itself.
VoiceIndicator(level = loudness, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
VoiceIndicator(level = null, color = MaterialTheme.colorScheme.primary, pattern = VoicePattern.Rings, modifier = Modifier.size(24.dp))

// Frosted glass over content that scrolls beneath it: the content behind is marked, and the glass shows it blurred and tinted.
val backdrop = rememberGlassBackdrop()
Box {
    LazyColumn(Modifier.fillMaxSize().glassBackdrop(backdrop)) { /* … */ }
    GlassSurface(backdrop, RoundedCornerShape(12.dp), tint = MaterialTheme.colorScheme.surface, modifier = Modifier.align(Alignment.BottomCenter)) {
        MessageBox()
    }
}

// The divider between two columns: the left-right resize pointer while the mouse is over it, on the JVM and native macOS.
Box(Modifier.width(6.dp).fillMaxHeight().horizontalResizeCursor())

// A raw text file of the app's, read with the app's own generated Res.
val terms = rawStringResource("files/legal/terms.md", Res::readBytes)
```

On the web, `TextCopy` and `rememberCopier` also copy on a page served over plain http, where browsers have no clipboard API, by falling back to the older way a click may still copy. Where nothing works, the state is `CopyState.Refused` and the control says so; nothing is thrown.

`TextCopy`'s wording is the app's: `CopyStrings` has English defaults, and an app passes its own for another language or to say what is copied, which is what a screen reader user hears.

### A Mac title bar the content is drawn under

On native macOS, an app that hides the window's title and draws its content under a transparent title bar, so the bar takes the app's own background, loses the system's title-bar double-click: the content takes the clicks. One call makes the bar transparent and gives the double-click back:

```kotlin
// In the window's content, where `window` is its NSWindow; 28 points is macOS's standard title bar.
remember(window) { window.drawUnderTitleBar(titleBarHeight = 28.0) }
```

A double-click in that strip, clear of the window buttons, does what the person chose in Desktop & Dock: Fill or Zoom fills the screen the window is on, and a second one puts it back; Minimize puts it in the Dock; Do Nothing does nothing. The content should leave the strip clear, except in full screen. Keep the returned `TitleBar` while the window is open, as `remember` does; `TitleBar.close()` stops watching for the double-click. This is native macOS only: a JVM window on a Mac has not been checked for the same fault yet.

## Documentation

The full documentation is in the module's section of the [knowledge base](../docs/knowledge/composables/README.md), which is mirrored to the repository's wiki.

## Third-party material

The three icons `TextCopy` draws, copy, check and warning, are the path data of Material icons from `androidx.compose.material:material-icons-core` and `material-icons-extended` 1.7.6, by The Android Open Source Project, under the Apache License 2.0. They are copied into [CopyIcons.kt](src/commonMain/kotlin/com/oddlyclever/composables/text/CopyIcons.kt), which keeps the original notice and says what was changed, so the module needs neither icon library.

The native macOS `NSCursor` hover workaround in [ResizeCursor.macos.kt](src/macosMain/kotlin/com/oddlyclever/composables/ResizeCursor.macos.kt) is derived from [coderwise/libs-mobile](https://github.com/coderwise/libs-mobile/blob/main/utils/src/macosMain/kotlin/com/coderwise/libs/utils/ResizeCursor.macos.kt), under the Apache License 2.0. The file carries the origin and modification notice describing the package move, drag-press tracking, and disposal cleanup.

## For coding agents

The module ships an [Agent Skill](https://agentskills.io/specification), `com-oddlyclever-composables-composables`, for the agents of projects that depend on it: what the library is for, how it's meant to be called, and the mistakes that compile. It is written at [src/commonMain/skills/com-oddlyclever-composables-composables/SKILL.md](src/commonMain/skills/com-oddlyclever-composables-composables/SKILL.md) and published inside every sources jar, at `commonMain/skills/com-oddlyclever-composables-composables/`.
