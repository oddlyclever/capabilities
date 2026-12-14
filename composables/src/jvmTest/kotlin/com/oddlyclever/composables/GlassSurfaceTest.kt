package com.oddlyclever.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import java.awt.image.BufferedImage
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Glass shows what is behind it, blurred and tinted, and is solid where it has nothing behind or cannot blur. */
@OptIn(ExperimentalTestApi::class)
class GlassSurfaceTest {
    private val tint = Color(0xFF202020)

    /** A window whose left half is red and right half blue, with glass across its lower half. */
    private fun shot(behind: Boolean, canBlur: Boolean = true): BufferedImage {
        lateinit var image: BufferedImage
        runDesktopComposeUiTest(width = 200, height = 200) {
            setContent {
                CompositionLocalProvider(LocalBackdropBlur provides canBlur) {
                    val backdrop = rememberGlassBackdrop()
                    Box(Modifier.fillMaxSize()) {
                        Box(Modifier.fillMaxSize().glassBackdrop(backdrop).background(Color.Blue)) {
                            Box(Modifier.size(100.dp, 200.dp).background(Color.Red))
                        }
                        GlassSurface(
                            backdrop = backdrop.takeIf { behind },
                            shape = RoundedCornerShape(0.dp),
                            tint = tint,
                            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(100.dp),
                        ) { Text("on the glass") }
                    }
                }
            }
            waitForIdle()
            onNodeWithText("on the glass").assertExists()
            image = onRoot().captureToImage().toAwtImage()
        }
        return image
    }

    private fun BufferedImage.at(x: Int, y: Int): Triple<Int, Int, Int> = getRGB(x, y).let { Triple(it shr 16 and 0xFF, it shr 8 and 0xFF, it and 0xFF) }

    @Test
    fun whatIsBehindShowsThroughTintedAndBlurred() {
        val image = shot(behind = true)
        // Above the glass the halves are as drawn.
        assertEquals(Triple(255, 0, 0), image.at(20, 20))
        // Through it, each side keeps its own colour under the tint.
        val (leftRed, _, leftBlue) = image.at(20, 190)
        val (rightRed, _, rightBlue) = image.at(180, 190)
        assertTrue(leftRed > leftBlue && rightBlue > rightRed, "left ${image.at(20, 190)}, right ${image.at(180, 190)}")
        assertTrue(leftRed < 255, "tinted: ${image.at(20, 190)}")
        // Where the halves meet, the edge is blurred: a little to the blue side there is still red.
        assertTrue(image.at(104, 190).first > rightRed, "blurred: ${image.at(104, 190)} against ${image.at(180, 190)}")
    }

    @Test
    fun itIsSolidWithNothingBehindOrWhereBlurCannotBeDrawn() {
        val solid = Triple(0x20, 0x20, 0x20)
        assertEquals(solid, shot(behind = false).at(20, 190))
        assertEquals(solid, shot(behind = true, canBlur = false).at(180, 190))
    }
}
