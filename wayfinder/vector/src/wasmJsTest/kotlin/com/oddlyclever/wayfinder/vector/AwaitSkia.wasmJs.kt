package com.oddlyclever.wayfinder.vector

import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.platform.registerSkikoComposeImplementation

@OptIn(InternalComposeUiApi::class)
actual suspend fun awaitSkia() = registerSkikoComposeImplementation()
