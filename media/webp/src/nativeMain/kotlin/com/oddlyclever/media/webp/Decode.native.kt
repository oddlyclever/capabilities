package com.oddlyclever.media.webp

import com.oddlyclever.media.webp.libwebp.WebPDecodeRGBA
import com.oddlyclever.media.webp.libwebp.WebPFree
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value

/**
 * Decodes these WebP bytes into straight (unpremultiplied) RGBA pixels in R, G, B, A byte order.
 *
 * Available on Kotlin/Native targets (`iosArm64`, `iosSimulatorArm64`, `macosArm64`, `linuxX64`, `linuxArm64`,
 * `mingwX64`) using the vendored `libwebp` decoder; not provided on JVM, Android, JS, or wasmJs.
 *
 * Decodes still WebP images (lossy, lossless, with or without alpha, and extended containers carrying metadata).
 * Animated WebP images are not decoded because `libwebp`'s `demux` library is not vendored, so they throw
 * [WebpException] along with empty, non-WebP, corrupt, or truncated inputs.
 *
 * Decoding is CPU-bound, so call it off the main thread.
 *
 * @throws WebpException when the bytes do not hold a still WebP image `libwebp` can decode.
 */
@OptIn(ExperimentalForeignApi::class)
fun ByteArray.decodeWebp(): RgbaPixels {
    if (isEmpty()) throw WebpException("cannot decode an empty byte array as WebP")
    // WebPDecodeRGBA accepts raw VP8/VP8L bitstreams without a RIFF/WEBP container, so guard the container header first.
    if (!isWebp()) throw WebpException("bytes do not have a WebP header")

    return memScoped {
        val width = alloc<IntVar>()
        val height = alloc<IntVar>()
        val decoded = this@decodeWebp.usePinned { pinned ->
            WebPDecodeRGBA(
                pinned.addressOf(0).reinterpret<UByteVar>(),
                this@decodeWebp.size.convert(),
                width.ptr,
                height.ptr,
            )
        } ?: throw WebpException("libwebp could not decode this WebP")

        try {
            val w = width.value
            val h = height.value
            if (w !in 1..RgbaPixels.MAX_DIMENSION || h !in 1..RgbaPixels.MAX_DIMENSION) {
                throw WebpException("libwebp decoded an invalid size $w × $h")
            }
            val byteCount = w.toLong() * h.toLong() * 4L
            if (byteCount > Int.MAX_VALUE) {
                throw WebpException("decoded WebP pixel buffer exceeds array limit: $w × $h")
            }
            RgbaPixels(w, h, decoded.readBytes(byteCount.toInt()))
        } finally {
            WebPFree(decoded)
        }
    }
}
