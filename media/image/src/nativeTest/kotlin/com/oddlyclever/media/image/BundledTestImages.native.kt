package com.oddlyclever.media.image

import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.posix.FILE
import platform.posix.fclose
import platform.posix.fwrite
import kotlin.random.Random

/**
 * The test images for the targets that bundle a codec, made with that codec, so Linux and Windows build the same ones;
 * each supplies how to open a file and where its temporary directory is.
 */
@OptIn(ExperimentalForeignApi::class)
internal class BundledTestImages(
    private val codec: BundledCodec,
    private val temporaryDirectory: String,
    private val open: (path: String, mode: String) -> CPointer<FILE>?,
) {
    fun gradient(width: Int, height: Int, alpha: Int): ByteArray {
        val bytes = ByteArray(width * height * 4)
        for (y in 0 until height) for (x in 0 until width) {
            val i = (y * width + x) * 4
            bytes[i] = (x * 255 / width).toByte(); bytes[i + 1] = 128.toByte(); bytes[i + 2] = 128.toByte()
            bytes[i + 3] = alpha.toByte()
        }
        return codec.encodePng(Raster(width, height, bytes))!!
    }

    fun twoTone(width: Int, height: Int, jpeg: Boolean): ByteArray {
        val bytes = ByteArray(width * height * 4)
        for (y in 0 until height) for (x in 0 until width) {
            val i = (y * width + x) * 4
            if (x < width / 2) bytes[i] = -1 else bytes[i + 2] = -1
            bytes[i + 3] = -1
        }
        val raster = Raster(width, height, bytes)
        return (if (jpeg) codec.encodeJpeg(raster, 95) else codec.encodePng(raster))!!
    }

    fun pixelAt(encoded: ByteArray, x: Int, y: Int): Int? {
        val raster = codec.decode(encoded) ?: return null
        val i = (y * raster.width + x) * 4
        fun b(k: Int) = raster.bytes[i + k].toInt() and 0xff
        return (b(3) shl 24) or (b(0) shl 16) or (b(1) shl 8) or b(2)
    }

    fun path(name: String): String = "$temporaryDirectory/$name"

    fun write(bytes: ByteArray, extension: String): String {
        val path = path("media-image-test-${Random.nextLong().toULong().toString(16)}.$extension")
        write(path, bytes)
        return path
    }

    @OptIn(ExperimentalForeignApi::class)
    private fun write(path: String, bytes: ByteArray) {
        val file = checkNotNull(open(path, "wb")) { "could not create $path" }
        try {
            val written = bytes.usePinned { fwrite(it.addressOf(0), 1.convert(), bytes.size.convert(), file) }
            check(written.toLong() == bytes.size.toLong()) { "wrote $written of ${bytes.size} bytes to $path" }
        } finally {
            fclose(file)
        }
    }
}
