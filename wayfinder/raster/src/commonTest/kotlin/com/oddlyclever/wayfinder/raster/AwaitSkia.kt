package com.oddlyclever.wayfinder.raster

/**
 * Waits until Skia can decode and draw, and installs Compose's Skia graphics. On JS its wasm module loads in the
 * background after the page starts, and a test that decodes an image before then fails on a missing function;
 * everywhere else it is ready at once. Since Compose 1.13 only a window installs Compose's graphics, so a test that
 * decodes or draws an `ImageBitmap` without one installs them here; installing twice is harmless.
 */
expect suspend fun awaitSkia()
