package com.oddlyclever.composables

/**
 * What a double-click on a window's title bar does, as the person chose in the system's settings. On macOS that is
 * Desktop & Dock's "Double-click a window's title bar to", which [titleBarAction] reads.
 */
enum class TitleBarAction {
    /** Fill the screen the window is on, or put it back where it was. */
    Zoom,

    /** Put the window in the Dock. */
    Minimize,

    /** Nothing. */
    Nothing,
}

/**
 * The action for macOS's setting: [setting] is `AppleActionOnDoubleClick` (`Maximize`, `Fill`, `Minimize` or `None`), and
 * null where it was never changed, which zooms; [legacyMinimize] is `AppleMiniaturizeOnDoubleClick`, all an older system
 * keeps. A value this does not know zooms, as the system's own default does.
 */
fun titleBarAction(setting: String?, legacyMinimize: Boolean): TitleBarAction = when (setting) {
    "Minimize" -> TitleBarAction.Minimize
    "None" -> TitleBarAction.Nothing
    null -> if (legacyMinimize) TitleBarAction.Minimize else TitleBarAction.Zoom
    else -> TitleBarAction.Zoom
}

/** A window's frame in screen points: where it is and how large. */
data class WindowFrame(val x: Double, val y: Double, val width: Double, val height: Double)

/**
 * Where a zoom puts a window that is at [current], on a screen whose usable area is [screen], having been at [restore]
 * before it last filled the screen: back at [restore] where it fills the screen now and has somewhere to go back to,
 * otherwise filling the screen. The second part of the answer is what to remember for the next zoom.
 */
fun zoomed(current: WindowFrame, screen: WindowFrame, restore: WindowFrame?): Pair<WindowFrame, WindowFrame?> =
    if (restore != null && fills(current, screen)) restore to null else screen to current

// Within a point: a window the system placed may sit a fraction off the screen's edges.
private fun fills(frame: WindowFrame, screen: WindowFrame): Boolean =
    kotlin.math.abs(frame.x - screen.x) < 1.0 && kotlin.math.abs(frame.y - screen.y) < 1.0 &&
        kotlin.math.abs(frame.width - screen.width) < 1.0 && kotlin.math.abs(frame.height - screen.height) < 1.0
