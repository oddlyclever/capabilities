/*
 * Derived from coderwise/libs-mobile (Apache License, Version 2.0):
 * https://github.com/coderwise/libs-mobile/blob/main/utils/src/macosMain/kotlin/com/coderwise/libs/utils/ResizeCursor.macos.kt
 *
 * Modifications: repackaged under com.oddlyclever.composables, added pressed-state tracking so dragging
 * off a narrow divider does not snap back to the arrow mid-drag, and added a finally block to restore
 * NSCursor.arrowCursor if the element leaves composition while hovered.
 */
package com.oddlyclever.composables

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import platform.AppKit.NSCursor

// Compose for native macOS cannot make a custom PointerIcon (its cursor wrapper is internal), so the
// system cursor is set directly while the pointer is over the element and put back to the arrow when it leaves.
actual fun Modifier.horizontalResizeCursor(): Modifier = cursorOnHover { NSCursor.resizeLeftRightCursor }

actual fun Modifier.verticalResizeCursor(): Modifier = cursorOnHover { NSCursor.resizeUpDownCursor }

private fun Modifier.cursorOnHover(cursor: () -> NSCursor): Modifier = pointerInput(Unit) {
    var active = false
    var hovered = false
    var pressed = false
    try {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                when (event.type) {
                    // Set again on every move: Compose resets the cursor when other hover icons change.
                    PointerEventType.Enter -> {
                        hovered = true
                        cursor().set()
                        active = true
                    }
                    PointerEventType.Move -> {
                        cursor().set()
                        active = true
                    }
                    PointerEventType.Press -> {
                        pressed = true
                        cursor().set()
                        active = true
                    }
                    PointerEventType.Release -> {
                        pressed = event.changes.any { it.pressed }
                        if (!pressed && !hovered && active) {
                            NSCursor.arrowCursor.set()
                            active = false
                        }
                    }
                    PointerEventType.Exit -> {
                        hovered = false
                        if (!pressed && active) {
                            NSCursor.arrowCursor.set()
                            active = false
                        }
                    }
                    else -> Unit
                }
            }
        }
    } finally {
        if (active) NSCursor.arrowCursor.set()
    }
}
