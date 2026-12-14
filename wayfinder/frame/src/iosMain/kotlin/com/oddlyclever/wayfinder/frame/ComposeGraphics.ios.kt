package com.oddlyclever.wayfinder.frame

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.registerSkikoComposeImplementation

// Compose marks the call internal, but it is the only way to install its Skia graphics without opening a window.
@OptIn(InternalComposeUiApi::class)
internal actual fun ensureComposeGraphics() = registerSkikoComposeImplementation()
