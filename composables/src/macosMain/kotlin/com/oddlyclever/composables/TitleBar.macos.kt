@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.oddlyclever.composables

import kotlinx.cinterop.useContents
import platform.AppKit.NSEvent
import platform.AppKit.NSEventMaskLeftMouseDown
import platform.AppKit.NSWindow
import platform.AppKit.NSWindowStyleMaskFullScreen
import platform.AppKit.NSWindowStyleMaskFullSizeContentView
import platform.AppKit.NSWindowTitleHidden
import platform.Foundation.NSMakeRect
import platform.Foundation.NSUserDefaults

/**
 * Draws this window's content under a transparent title bar, with no title and the window buttons kept, so the bar takes
 * the content's own background and not the system's light or dark; and gives back the title-bar double-click the content
 * would otherwise swallow.
 *
 * A double-click in the top [titleBarHeight] points of the window, clear of the window buttons, does what the person
 * chose in Desktop & Dock ([titleBarAction]): Fill or Zoom fills the usable area of the screen the window is on, and a
 * second one puts it back where it was; Minimize puts it in the Dock; Do Nothing does nothing. Every click still reaches
 * the content. The content should leave the top [titleBarHeight] points clear, except in full screen, where there is no
 * bar.
 *
 * Keep the returned [TitleBar] for as long as the window is open: the system watches for the double-click only while it
 * is held, and [TitleBar.close] stops it.
 */
fun NSWindow.drawUnderTitleBar(titleBarHeight: Double): TitleBar {
    titlebarAppearsTransparent = true
    titleVisibility = NSWindowTitleHidden
    styleMask = styleMask or NSWindowStyleMaskFullSizeContentView
    return TitleBar(this, titleBarHeight)
}

/** The title bar a window's content is drawn under ([drawUnderTitleBar]), and the watch for its double-click. */
class TitleBar internal constructor(private val window: NSWindow, private val height: Double) {
    // Where the window was before it last filled the screen, to put it back.
    private var restore: WindowFrame? = null

    private var monitor: Any? = NSEvent.addLocalMonitorForEventsMatchingMask(NSEventMaskLeftMouseDown) { event ->
        if (event != null && event.window == window && event.clickCount == 2L && !inFullScreen()) {
            val (x, y) = event.locationInWindow.useContents { x to y }
            val top = window.contentView?.frame?.useContents { size.height } ?: 0.0
            if (y >= top - height && x > BUTTONS_WIDTH) act()
        }
        event
    }

    /** Stops watching for the double-click. The title bar stays transparent. */
    fun close() {
        monitor?.let { NSEvent.removeMonitor(it) }
        monitor = null
    }

    /** Zooms the window as a title-bar double-click would: fills its screen, or puts it back. */
    fun zoom() {
        val screen = window.screen?.visibleFrame?.useContents { WindowFrame(origin.x, origin.y, size.width, size.height) } ?: return
        val current = window.frame.useContents { WindowFrame(origin.x, origin.y, size.width, size.height) }
        val (to, remember) = zoomed(current, screen, restore)
        restore = remember
        window.setFrame(NSMakeRect(to.x, to.y, to.width, to.height), display = true, animate = true)
    }

    private fun act() {
        val defaults = NSUserDefaults.standardUserDefaults
        when (titleBarAction(defaults.stringForKey("AppleActionOnDoubleClick"), defaults.boolForKey("AppleMiniaturizeOnDoubleClick"))) {
            TitleBarAction.Zoom -> zoom()
            TitleBarAction.Minimize -> window.miniaturize(null)
            TitleBarAction.Nothing -> Unit
        }
    }

    private fun inFullScreen(): Boolean = window.styleMask and NSWindowStyleMaskFullScreen != 0uL

    private companion object {
        /** How wide the window buttons are at the title bar's left, where a double-click is theirs, in points. */
        const val BUTTONS_WIDTH: Double = 80.0
    }
}
