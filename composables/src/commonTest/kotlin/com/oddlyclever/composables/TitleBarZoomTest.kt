package com.oddlyclever.composables

import kotlin.test.Test
import kotlin.test.assertEquals

class TitleBarZoomTest {
    @Test
    fun theSystemSettingChoosesTheAction() {
        assertEquals(TitleBarAction.Zoom, titleBarAction(null, legacyMinimize = false))
        assertEquals(TitleBarAction.Zoom, titleBarAction("Fill", legacyMinimize = false))
        assertEquals(TitleBarAction.Zoom, titleBarAction("Maximize", legacyMinimize = false))
        assertEquals(TitleBarAction.Minimize, titleBarAction("Minimize", legacyMinimize = false))
        assertEquals(TitleBarAction.Nothing, titleBarAction("None", legacyMinimize = false))
        assertEquals(TitleBarAction.Minimize, titleBarAction(null, legacyMinimize = true))
        assertEquals(TitleBarAction.Zoom, titleBarAction("SomethingNew", legacyMinimize = false))
    }

    private val screen = WindowFrame(0.0, 40.0, 1512.0, 920.0)
    private val small = WindowFrame(200.0, 300.0, 900.0, 600.0)

    @Test
    fun aZoomFillsTheScreenAndTheNextPutsItBack() {
        val (filled, remembered) = zoomed(small, screen, restore = null)
        assertEquals(screen, filled)
        assertEquals(small, remembered)
        val (back, cleared) = zoomed(filled, screen, remembered)
        assertEquals(small, back)
        assertEquals(null, cleared)
    }

    @Test
    fun aWindowMovedOrResizedSinceItFilledTheScreenFillsItAgain() {
        val moved = WindowFrame(10.0, 50.0, 1000.0, 700.0)
        assertEquals(screen to moved, zoomed(moved, screen, restore = small))
    }
}
