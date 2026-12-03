package com.oddlyclever.media.image

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Pins the pixel work that targets with a bundled codec share: downsizing by area averaging without colour bleeding
 * from transparent pixels, the eight EXIF turns, and the failures [compressWithBundledCodec] reports. The codec here
 * is a stand-in, so these run on every target, not only those that bundle one.
 */
class BundledCodecTest {

    private val red = byteArrayOf(-1, 0, 0, -1)
    private val blue = byteArrayOf(0, 0, -1, -1)
    private val clear = byteArrayOf(0, 0, -1, 0)

    private fun image(width: Int, height: Int, vararg pixels: ByteArray) =
        Raster(width, height, pixels.fold(ByteArray(0)) { all, p -> all + p })

    private fun Raster.pixel(x: Int, y: Int) = bytes.copyOfRange((y * width + x) * 4, (y * width + x) * 4 + 4).toList()

    @Test
    fun downscaleAveragesTheSourcePixelsEachResultPixelCovers() {
        val result = downscale(image(4, 1, red, red, blue, blue), 2, 1)
        assertEquals(red.toList(), result.pixel(0, 0), "left half")
        assertEquals(blue.toList(), result.pixel(1, 0), "right half")

        val mixed = downscale(image(2, 1, red, blue), 1, 1).pixel(0, 0).map { it.toInt() and 0xff }
        assertEquals(listOf(128, 0, 128, 255), mixed, "red and blue averaged")
    }

    @Test
    fun downscaleCoversAFractionalShareOfEdgePixels() {
        // Three pixels into two: each result pixel takes one and a half, so the middle one is split between them.
        val result = downscale(image(3, 1, red, blue, blue), 2, 1)
        val left = result.pixel(0, 0).map { it.toInt() and 0xff }
        assertEquals(listOf(170, 0, 85, 255), left, "two thirds red, one third blue")
        assertEquals(blue.toList(), result.pixel(1, 0), "all blue")
    }

    @Test
    fun aTransparentPixelLendsNoColour() {
        val result = downscale(image(2, 1, red, clear), 1, 1).pixel(0, 0).map { it.toInt() and 0xff }
        assertEquals(listOf(255, 0, 0, 128), result, "half-transparent red, with no blue from the clear pixel")
    }

    @Test
    fun downscaleLeavesAnImageAlreadySmallEnough() {
        val source = image(2, 1, red, blue)
        assertTrue(downscale(source, 2, 1) === source, "the same pixels, not a copy")
    }

    @Test
    fun eachOrientationStandsTheImageUpright() {
        // Stored as one row, red then blue; where each ends up once turned.
        val stored = image(2, 1, red, blue)
        val expected = mapOf(
            1 to (listOf(red, blue) to (2 to 1)),
            2 to (listOf(blue, red) to (2 to 1)),
            3 to (listOf(blue, red) to (2 to 1)),
            4 to (listOf(red, blue) to (2 to 1)),
            5 to (listOf(red, blue) to (1 to 2)),
            6 to (listOf(red, blue) to (1 to 2)),
            7 to (listOf(blue, red) to (1 to 2)),
            8 to (listOf(blue, red) to (1 to 2)),
        )
        for ((orientation, outcome) in expected) {
            val (pixels, size) = outcome
            val result = upright(stored, orientation)
            assertEquals(size, result.width to result.height, "size for orientation $orientation")
            assertContentEquals(pixels.fold(ByteArray(0)) { all, p -> all + p }, result.bytes, "pixels for orientation $orientation")
        }
    }

    @Test
    fun aQuarterTurnMovesTheTopRowToTheRightColumn() {
        // 2 by 2: red across the top, blue across the bottom. Turned clockwise, red runs down the right side.
        val result = upright(image(2, 2, red, red, blue, blue), 6)
        assertEquals(red.toList(), result.pixel(1, 0), "top right")
        assertEquals(red.toList(), result.pixel(1, 1), "bottom right")
        assertEquals(blue.toList(), result.pixel(0, 0), "top left")
    }

    private class FakeCodec(private val decoded: Raster?) : BundledCodec {
        var jpegSize: Pair<Int, Int>? = null
        override fun decode(encoded: ByteArray) = decoded
        override fun encodeJpeg(pixels: Raster, quality: Int): ByteArray {
            jpegSize = pixels.width to pixels.height
            return byteArrayOf(-1, -40, -1, -39)
        }
        override fun encodePng(pixels: Raster) = byteArrayOf(1)
    }

    @Test
    fun theResultIsNoLargerThanTheBoundingBox() {
        val codec = FakeCodec(Raster(400, 200, ByteArray(400 * 200 * 4) { -1 }))
        val result = compressWithBundledCodec(byteArrayOf(0), BytesSource, ImageFormat.Jpeg, 100, 80, false, codec).getOrThrow()
        assertEquals(100 to 50, result.width to result.height, "fitted to 100 a side")
        assertEquals(100 to 50, codec.jpegSize, "what the encoder was given")
        assertEquals("image/jpeg", result.contentType)
    }

    @Test
    fun aPanoramaWiderThanAWebpMayBeIsStillDownsized() {
        val codec = FakeCodec(Raster(20_000, 2, ByteArray(20_000 * 2 * 4) { -1 }))
        val result = compressWithBundledCodec(byteArrayOf(0), BytesSource, ImageFormat.Jpeg, 2048, 80, false, codec)
        val image = result.getOrElse { throw AssertionError("a 20000-pixel source failed: $it", it) }
        assertEquals(2048, image.width, "fitted to 2048 wide")
    }

    @Test
    fun undecodableBytesAreDecodeFailed() {
        val failure = compressWithBundledCodec(byteArrayOf(1, 2), BytesSource, ImageFormat.Png, 100, 80, false, FakeCodec(null))
        val error = assertIs<ImageProcessingException.DecodeFailed>(failure.exceptionOrNull(), "got ${failure.exceptionOrNull()}")
        assertEquals(BytesSource, error.uri)
    }

    @Test
    fun transparencyIsRefusedForJpeg() {
        val codec = FakeCodec(image(2, 1, red, clear))
        val failure = compressWithBundledCodec(byteArrayOf(0), BytesSource, ImageFormat.Jpeg, 100, 80, false, codec)
        assertIs<ImageProcessingException.AlphaNotRepresentable>(failure.exceptionOrNull(), "got ${failure.exceptionOrNull()}")
    }
}
