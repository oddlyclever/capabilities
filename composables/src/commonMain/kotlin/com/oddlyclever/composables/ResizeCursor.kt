package com.oddlyclever.composables

import androidx.compose.ui.Modifier

/**
 * Shows the platform's horizontal (left-right) resize pointer while hovering over this element,
 * for draggable column or split-pane dividers.
 *
 * It works on the JVM and native macOS. On Android, iOS and the web it returns this modifier unchanged.
 */
expect fun Modifier.horizontalResizeCursor(): Modifier

/**
 * Shows the platform's vertical (up-down) resize pointer while hovering over this element,
 * for draggable row or split-pane dividers.
 *
 * It works on the JVM and native macOS. On Android, iOS and the web it returns this modifier unchanged.
 */
expect fun Modifier.verticalResizeCursor(): Modifier
