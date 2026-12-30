---
name: com-oddlyclever-composables-composables
description: >-
  Copy text to the clipboard from Compose Multiplatform with one composable:
  TextCopy shows text with a copy icon, copies on tap, ticks when copied,
  warns when refused, and is one labelled button to a screen reader;
  rememberCopier does the same for an app's own copy button. It works on the
  web over plain http too, where navigator.clipboard does not exist. Use
  instead of LocalClipboardManager, UIPasteboard or navigator.clipboard by
  hand. Also TextShimmer, a "Thinking…" or loading label with a band of
  colour sweeping across it, and Modifier.shimmer for any content;
  GlassSurface, frosted glass that blurs what scrolls behind it;
  VoiceIndicator, an animated microphone or recording level; and on native
  macOS, content drawn under a transparent title bar with double-click to
  zoom kept. Also conditional modifiers (addIf, addIfNotNull, addIfNull),
  optional test tags, ripple-free clicks, hex colours, pixel, dp and sp
  conversions, window-width checks, glowing text, and raw text files read
  with the app's own resources.
license: Apache-2.0
metadata:
  version: "0.0.11"
  repository: https://github.com/oddlyclever/capabilities
---

# composables

`com.oddlyclever.composables:composables`, package `com.oddlyclever.composables`, with text components in `com.oddlyclever.composables.text`. Called from Kotlin only.

## What it solves

Copying text looks like one line, and it is not. On the web the clipboard API exists only on https or localhost, so a copy button that works in development does nothing on a site served over plain http, and silently. A copy control also needs to say that it worked, say when it did not, and be usable with a screen reader. `TextCopy` and `rememberCopier` do all of that once, on every target, so an app does not write it again for each screen.

Showing that work is under way without a spinner is the other part people keep writing: a label such as "Thinking…" with a band of colour sweeping across its letters, the way agent tools show they are working. `TextShimmer` is that label, and an indeterminate progress indicator to a screen reader while it runs. `Modifier.shimmer` sweeps the same band across anything else drawn: an icon, a placeholder, a row.

## How it is meant to be used

Text the user may want to copy:

```kotlin
import com.oddlyclever.composables.text.CopyStrings
import com.oddlyclever.composables.text.TextCopy

TextCopy(
    text = "Ada Lovelace · @ada",
    copies = "@ada", // what goes on the clipboard; defaults to the text
    strings = CopyStrings(copy = "Copy the handle", copied = "Copied the handle"),
)
```

A copy control of the app's own, sharing the same copying and states:

```kotlin
import com.oddlyclever.composables.text.CopyState
import com.oddlyclever.composables.text.rememberCopier

val copier = rememberCopier()
Button(onClick = { copier.copy(orderId) }) {
    Text(if (copier.state == CopyState.Copied) "Copied" else "Copy order number")
}
```

`copier.state` is `Ready`, `Copied` for a moment after a copy, or `Refused` until the next copy. Nothing throws: a platform that will not copy gives `Refused`.

A label for work under way, muted with a darker band by default, or rotating through the app's colours, one per pass:

```kotlin
import com.oddlyclever.composables.ShimmerMotion
import com.oddlyclever.composables.text.TextShimmer

TextShimmer("Thinking for ${seconds}s", active = working)

TextShimmer(
    text = "Searching",
    colors = listOf(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary),
    motion = ShimmerMotion.Bounce, // back and forth, like a scanner; Sweep, the default, goes one way and pauses
)
```

The same band on other content, here a placeholder block, dim outside the band:

```kotlin
import com.oddlyclever.composables.shimmer

Box(
    Modifier.size(120.dp, 16.dp)
        .shimmer(MaterialTheme.colorScheme.onSurface, base = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f))
        .background(Color.Black, RoundedCornerShape(4.dp)) // any opaque colour: the shimmer recolours it
)
```

`sweepMillis`, `pauseMillis` and `band` (a fraction of the width) tune the timing and the band. Only drawing changes as the band moves, so it costs no recomposition.

A surface that floats over content scrolling beneath it, such as a message box over a conversation, is frosted glass with `GlassSurface`: the content behind is marked with `Modifier.glassBackdrop`, and the glass shows the part of it underneath, blurred and covered with a tint, with its own content on top.

```kotlin
import com.oddlyclever.composables.GlassSurface
import com.oddlyclever.composables.glassBackdrop
import com.oddlyclever.composables.rememberGlassBackdrop

val backdrop = rememberGlassBackdrop()
Box {
    LazyColumn(Modifier.fillMaxSize().glassBackdrop(backdrop)) { /* … */ }
    GlassSurface(backdrop, RoundedCornerShape(12.dp), tint = MaterialTheme.colorScheme.surface, modifier = Modifier.align(Alignment.BottomCenter)) {
        MessageBox()
    }
}
```

With no backdrop, or where `LocalBackdropBlur` is false, the same call draws a solid surface in the tint, so it needs no platform check at the call. `GlassDefaults` holds the blur and the tint's strength it uses unless told otherwise.

A live microphone is shown with `VoiceIndicator`, not with a hand-drawn animation: a small drawing for the inside of a button, in one colour. Pass it the loudness as a number from 0 to 1 and it rests almost still in silence and moves with the voice; pass `null` where the app has no measure of the sound and it moves by itself.

```kotlin
import com.oddlyclever.composables.VoiceIndicator
import com.oddlyclever.composables.VoicePattern

VoiceIndicator(level = loudness, color = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
VoiceIndicator(level = null, color = MaterialTheme.colorScheme.primary, pattern = VoicePattern.Bars, modifier = Modifier.size(20.dp))
```

`VoicePattern` is `Wave` (the default), `Bars`, `Dots`, `Rings` or `Breathing`. It carries no semantics, so the button around it says that it is listening, and an app that honours reduced motion passes `animated = false`. The level need not be fitted to any scale: the indicator learns the quietest and loudest it is given. In silence the wave keeps rolling slowly (`rollsWhenQuiet`, on by default), and `PulseRing`, laid behind a round button in a `Box`, adds a ring spreading from its edge while `active`.

A native macOS window whose content is drawn up under a transparent title bar, so the bar takes the app's own background, takes one call in `macosMain`. It also gives back the title-bar double-click, which the content would otherwise swallow:

```kotlin
import com.oddlyclever.composables.drawUnderTitleBar

// `window` is the NSWindow; 28 points is macOS's standard title bar
val titleBar = remember(window) { window.drawUnderTitleBar(titleBarHeight = 28.0) }
DisposableEffect(titleBar) { onDispose { titleBar.close() } }
```

A double-click in that strip does what the person chose in Desktop & Dock: fills the screen the window is on and then puts it back, minimizes, or does nothing. `titleBar.zoom()` does the first of these from the app's own control. Leave the top `titleBarHeight` points of the content clear, except in full screen, where there is no bar. `TitleBarAction`, `titleBarAction`, `WindowFrame` and `zoomed` are the same choices in common code, for a window this call does not cover.

## Invariants and traps

- **Leaving `strings` at its default where the label matters.** The defaults say only "Copy" and "Copied", in English. A screen reader user hears nothing else, so pass `CopyStrings` that say what is copied, in the app's language.
- **Calling `copy` outside a click.** Some browsers copy only in answer to a user gesture; from a `LaunchedEffect` or a timer the state will be `Refused`.
- **Expecting `addIfNull` to hand over the value.** It runs only when the value is null, so its lambda takes nothing; `addIfNotNull` is the one that passes the value in.
- **Keeping `rememberIsMultiPane()` in a variable across recompositions.** It follows the window as it is resized or turned.
- **`String.toColor` with a colour name.** It reads `#RRGGBB` and `#AARRGGBB` only, with or without the `#`, and answers `Color.Unspecified` for anything else, "red" included.
- **A `TextShimmer` whose band does not show.** The band recolours the letters to `colors`, so a `color` as bright as the band hides it. Keep `color` dimmer, as the default half-colour does, or pass a band colour that stands out from the text.
- **Dimming content with alpha under `Modifier.shimmer`.** The band keeps each pixel's opacity, so a half-transparent text stays half-transparent where the band crosses it. Draw the content opaque and pass the dim colour as `base`.
- **Leaving a shimmer running after the work is done.** It runs while it is on screen; pass `active = false`, or show plain text, once the work it stands for has finished.
- **Expecting `Modifier.shimmer` to draw over the background.** It recolours only what the content after it in the chain draws; put it before `background` to shimmer a block, after it to shimmer only the content.
- **Expecting `rawStringResource` to find the app's files by itself.** It reads with the reader it is given; pass the app's own `Res::readBytes`. A library's `Res` reads only that library's files.
- **Expecting colours from a `TextShimmer`'s style or spans.** Its letters are drawn in `color` and the band's colours only.
- **Writing a second "is loading" announcement next to a running `TextShimmer`.** It already tells a screen reader that it is in progress; another live region repeats it.
- **Passing `colors = emptyList()` to stop the shimmer.** It does stop the band, but `active = false` says so and also drops the progress semantics.
- **A `GlassSurface` inside what carries `glassBackdrop`.** The glass would then be part of the drawing it shows; put the two side by side, the glass over the content in a `Box`.
- **Blurring where the platform cannot.** Android draws no blur before version 12. Provide `LocalBackdropBlur provides false` there, and the glass is drawn solid in its tint rather than letting the content show through sharp.
- **Calling `drawUnderTitleBar` outside `remember`.** Each call adds another watch for the double-click, so a window that recomposes ends up zooming several times for one double-click. Call it once for each window, and `close()` the `TitleBar` when done.
- **Looking for `drawUnderTitleBar` in common or JVM code.** It is an extension on AppKit's `NSWindow` and exists in the native macOS target only; a desktop JVM window has no equivalent here.

## What moved, and what it used to be called

The module was first released in 0.0.7 as `sundries-compose`, and its API has only grown since.

- **Since 0.0.10, the module is `composables`.** The artifact `com.oddlyclever:sundries-compose` became `com.oddlyclever.composables:composables`, and the package `com.oddlyclever.sundries` became `com.oddlyclever.composables`, `.text` included. Code written for 0.0.9 or earlier changes its dependency and its imports; no declaration changed.

- **Since 0.0.10, `NSWindow.drawUnderTitleBar` and `TitleBar` exist on native macOS,** with `TitleBarAction`, `titleBarAction`, `WindowFrame` and `zoomed` in common code. Code written for 0.0.9 or earlier that set `titlebarAppearsTransparent` and the full-size content style itself lost the title-bar double-click, and can use this instead.

- **Since 0.0.10, `VoiceIndicator`, `VoicePattern` and `PulseRing` exist.** Code written for 0.0.9 or earlier that drew its own microphone animation can use them instead.

- **Since 0.0.10, `Modifier.horizontalResizeCursor()` and `Modifier.verticalResizeCursor()` exist,** for the dividers of columns and split panes. They show the resize pointer on hover on the JVM and native macOS, and change nothing on Android, iOS or the web, where a browser's own resize cursor is not set.

- **Since 0.0.10, `GlassSurface`, `Modifier.glassBackdrop`, `rememberGlassBackdrop`, `GlassDefaults` and `LocalBackdropBlur` exist.** Code written for 0.0.9 or earlier that drew a translucent overlay over scrolling content can use them instead.

- **Since 0.0.10, `TextShimmer`, `Modifier.shimmer` and `ShimmerMotion` exist.** Code written for 0.0.9 or earlier that drew its own animated gradient over a "loading" label can use them instead.

## What it is not for

It puts plain text on the clipboard; it does not read the clipboard, or copy images, files or styled text. `VoiceIndicator` draws a loudness the app gives it, and does not record or measure sound. No animation here follows the system's reduced-motion setting by itself: the app reads it and passes `active` or `animated` as false. It is a set of separate pieces over Material 3, not a design system or a theme.
