package com.oddlyclever.wayfinder.raster

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.registerSkikoComposeImplementation

@OptIn(InternalComposeUiApi::class)
actual suspend fun awaitSkia() = registerSkikoComposeImplementation()
