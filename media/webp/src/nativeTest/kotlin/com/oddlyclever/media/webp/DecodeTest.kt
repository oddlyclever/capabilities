package com.oddlyclever.media.webp

import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/**
 * Pins [decodeWebp] on Kotlin/Native targets: lossless and lossy WebP with straight-alpha transparency, extended
 * containers carrying EXIF metadata, and refusal of empty, non-WebP, truncated, and animated WebP inputs.
 */
class DecodeTest {

    @Test
    fun decodesLosslessWithExactStraightAlphaPixels() {
        val width = 12
        val height = 8
        val bytes = ByteArray(width * height * 4)
        for (y in 0 until height) for (x in 0 until width) {
            val i = (y * width + x) * 4
            val alpha = when {
                y < 2 -> 0
                y < 5 -> 128
                else -> 255
            }
            // WebPEncodeLosslessRGBA zeroes RGB under alpha == 0 (non-exact mode); alpha == 128 tests straight alpha.
            bytes[i] = if (alpha == 0) 0 else (x * 20).toByte()
            bytes[i + 1] = if (alpha == 0) 0 else (y * 30).toByte()
            bytes[i + 2] = if (alpha == 0) 0 else ((x + y) * 10).toByte()
            bytes[i + 3] = alpha.toByte()
        }
        val encoded = RgbaPixels(width, height, bytes).encodeToWebp(compression = WebpCompression.Lossless)
        val decoded = encoded.decodeWebp()
        assertEquals(width, decoded.width, "width was ${decoded.width}")
        assertEquals(height, decoded.height, "height was ${decoded.height}")
        assertContentEquals(bytes, decoded.bytes, "lossless RGBA bytes differed")
    }

    @Test
    fun decodesLossyWithAlpha() {
        val width = 32
        val height = 32
        val bytes = ByteArray(width * height * 4)
        for (y in 0 until height) for (x in 0 until width) {
            val i = (y * width + x) * 4
            if (y < height / 2) {
                bytes[i] = 220.toByte()
                bytes[i + 1] = 40.toByte()
                bytes[i + 2] = 40.toByte()
                bytes[i + 3] = 128.toByte()
            } else {
                bytes[i] = 30.toByte()
                bytes[i + 1] = 80.toByte()
                bytes[i + 2] = 220.toByte()
                bytes[i + 3] = 255.toByte()
            }
        }
        val encoded = RgbaPixels(width, height, bytes).encodeToWebp(quality = 90)
        val decoded = encoded.decodeWebp()
        assertEquals(width, decoded.width, "width was ${decoded.width}")
        assertEquals(height, decoded.height, "height was ${decoded.height}")

        val topSample = (4 * width + 16) * 4
        val topR = decoded.bytes[topSample].toInt() and 0xFF
        val topA = decoded.bytes[topSample + 3].toInt() and 0xFF
        assertTrue(topR > 160, "expected translucent red R > 160, got $topR")
        assertTrue(abs(topA - 128) <= 8, "expected translucent alpha near 128, got $topA")

        val bottomSample = (24 * width + 16) * 4
        val bottomB = decoded.bytes[bottomSample + 2].toInt() and 0xFF
        val bottomA = decoded.bytes[bottomSample + 3].toInt() and 0xFF
        assertTrue(bottomB > 160, "expected opaque blue B > 160, got $bottomB")
        assertEquals(255, bottomA, "expected opaque alpha 255, got $bottomA")
    }

    @Test
    fun decodesExtendedWebpWithExifMetadata() {
        val width = 8
        val height = 8
        val bytes = ByteArray(width * height * 4) { idx ->
            when (idx % 4) {
                0 -> 40.toByte()
                1 -> 180.toByte()
                2 -> 90.toByte()
                else -> 255.toByte()
            }
        }
        val encoded = RgbaPixels(width, height, bytes).encodeToWebp(
            compression = WebpCompression.Lossless,
            metadata = WebpMetadata(location = GpsLocation(45.4215, -75.6972), software = "Acme"),
        )
        assertEquals("VP8X", encoded.chunkIds().first(), "chunks ${encoded.chunkIds()}")
        val decoded = encoded.decodeWebp()
        assertEquals(width, decoded.width, "width was ${decoded.width}")
        assertEquals(height, decoded.height, "height was ${decoded.height}")
        assertContentEquals(bytes, decoded.bytes, "extended WebP RGBA bytes differed")
    }

    @Test
    fun refusesInvalidAndUnsupportedBytes() {
        assertFailsWith<WebpException>("empty bytes") { ByteArray(0).decodeWebp() }
        assertFailsWith<WebpException>("plain text") { "not a webp".encodeToByteArray().decodeWebp() }
        assertFailsWith<WebpException>("PNG header") {
            byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0, 0, 0, 0, 0).decodeWebp()
        }
        assertFailsWith<WebpException>("truncated RIFF/WEBP") {
            ("RIFF".encodeToByteArray() + byteArrayOf(12, 0, 0, 0) + "WEBP".encodeToByteArray() + byteArrayOf(0, 0, 0, 0)).decodeWebp()
        }

        val vp8xPayload = ByteArray(10).apply {
            this[0] = 0x02 // ANIMATION_FLAG
            this[4] = 1; this[7] = 1 // 2x2 canvas (width - 1, height - 1)
        }
        val animPayload = ByteArray(6)
        val riffBody = "WEBP".encodeToByteArray() +
            "VP8X".encodeToByteArray() + le32(vp8xPayload.size) + vp8xPayload +
            "ANIM".encodeToByteArray() + le32(animPayload.size) + animPayload
        val animatedHeader = "RIFF".encodeToByteArray() + le32(riffBody.size) + riffBody
        assertFailsWith<WebpException>("animated WebP") { animatedHeader.decodeWebp() }
    }

    private fun le32(v: Int): ByteArray = byteArrayOf(
        v.toByte(),
        (v ushr 8).toByte(),
        (v ushr 16).toByte(),
        (v ushr 24).toByte(),
    )
}
