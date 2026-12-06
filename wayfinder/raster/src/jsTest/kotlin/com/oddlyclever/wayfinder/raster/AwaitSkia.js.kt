package com.oddlyclever.wayfinder.raster

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.registerSkikoComposeImplementation
import kotlinx.coroutines.await
import org.jetbrains.skiko.InternalSkikoApi
import org.jetbrains.skiko.wasm.awaitSkiko

// Skiko's own readiness callback is internal; this promise is the public way to wait for the same thing.
@OptIn(InternalSkikoApi::class, InternalComposeUiApi::class)
actual suspend fun awaitSkia() {
    awaitSkiko.await()
    registerSkikoComposeImplementation()
}
