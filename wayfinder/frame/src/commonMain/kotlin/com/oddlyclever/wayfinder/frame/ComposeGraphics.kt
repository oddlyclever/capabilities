package com.oddlyclever.wayfinder.frame

/**
 * Makes sure Compose can make an `ImageBitmap` and draw into it outside a composition. Since Compose 1.13 only a
 * window installs Compose's Skia graphics on the targets that draw with Skia, so a map frame drawn on a server, in a
 * background job or before any window opens would otherwise fail with "No Compose UI graphics implementation is
 * registered". Installing again what is already installed is harmless. Android draws with its own canvas and needs
 * nothing.
 */
internal expect fun ensureComposeGraphics()
