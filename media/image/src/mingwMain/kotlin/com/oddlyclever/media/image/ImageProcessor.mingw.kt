package com.oddlyclever.media.image

import com.oddlyclever.media.image.stb.media_image_stb_decode
import com.oddlyclever.media.image.stb.media_image_stb_encode_jpeg
import com.oddlyclever.media.image.stb.media_image_stb_encode_png
import com.oddlyclever.media.image.stb.media_image_stb_free
import com.oddlyclever.media.webp.decodeWebp
import com.oddlyclever.media.webp.isWebp
import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.IntVar
import kotlinx.cinterop.UByteVar
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.readBytes
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.usePinned
import kotlinx.cinterop.value
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.withContext
import kotlinx.cinterop.wcstr
import platform.posix._wfopen

/**
 * Windows' own image codecs are reached through COM, which a library cannot assume its caller has set up on the thread,
 * so the codec is bundled, as on Linux: stb decodes JPEG, PNG and a GIF's first frame and encodes JPEG and PNG,
 * media-webp's libwebp decodes and encodes WebP, and the downsizing and turning upright are media-image's own, shared
 * with Linux. Nothing is needed on the machine beyond the C runtime.
 */
actual class ImageProcessor {

    actual suspend fun compressImage(
        uri: String,
        format: ImageFormat,
        maxDimension: Int,
        quality: Int,
        keepMetadata: Boolean,
    ): Result<ProcessedImage> = readSource(uri).fold(
        // stb decodes from memory, so the file is read whole either way and the bytes form loses nothing here.
        onSuccess = { compress(it, uri, format, maxDimension, quality, keepMetadata) },
        onFailure = { Result.failure(it) },
    )

    actual suspend fun compressImage(
        bytes: ByteArray,
        format: ImageFormat,
        maxDimension: Int,
        quality: Int,
        keepMetadata: Boolean,
    ): Result<ProcessedImage> = compress(bytes, BytesSource, format, maxDimension, quality, keepMetadata)

    @OptIn(ExperimentalForeignApi::class)
    actual suspend fun readSource(uri: String): Result<ByteArray> = withContext(Dispatchers.IO) {
        // _wfopen, not fopen: fopen takes a path in the system code page, so one in any other language would not open.
        readFile(uri) { path -> _wfopen(path.wcstr, "rb".wcstr) }
    }

    private suspend fun compress(
        encoded: ByteArray,
        source: String,
        format: ImageFormat,
        maxDimension: Int,
        quality: Int,
        keepMetadata: Boolean,
    ): Result<ProcessedImage> = withContext(Dispatchers.Default) {
        compressWithBundledCodec(encoded, source, format, maxDimension, quality, keepMetadata, StbCodec)
    }
}

/** stb through media-image's bridge, with WebP handed to media-webp. The same as Linux's, which it must stay. */
@OptIn(ExperimentalForeignApi::class)
internal object StbCodec : BundledCodec {

    override fun decode(encoded: ByteArray): Raster? {
        if (encoded.isEmpty()) return null
        if (encoded.isWebp()) return encoded.decodeWebp().let { Raster(it.width, it.height, it.bytes) }
        return memScoped {
            val width = alloc<IntVar>()
            val height = alloc<IntVar>()
            val decoded = encoded.usePinned {
                media_image_stb_decode(it.addressOf(0).reinterpret(), encoded.size, width.ptr, height.ptr)
            } ?: return@memScoped null
            try {
                Raster(width.value, height.value, decoded.copy(width.value.toLong() * height.value * 4))
            } finally {
                media_image_stb_free(decoded)
            }
        }
    }

    override fun encodeJpeg(pixels: Raster, quality: Int): ByteArray? = encode { length ->
        pixels.bytes.usePinned {
            media_image_stb_encode_jpeg(it.addressOf(0).reinterpret(), pixels.width, pixels.height, quality, length)
        }
    }

    override fun encodePng(pixels: Raster): ByteArray? = encode { length ->
        pixels.bytes.usePinned {
            media_image_stb_encode_png(it.addressOf(0).reinterpret(), pixels.width, pixels.height, length)
        }
    }

    private fun encode(call: (CPointer<IntVar>) -> CPointer<UByteVar>?): ByteArray? = memScoped {
        val length = alloc<IntVar>()
        val encoded = call(length.ptr) ?: return@memScoped null
        try {
            encoded.copy(length.value.toLong())
        } finally {
            media_image_stb_free(encoded)
        }
    }

    private fun CPointer<UByteVar>.copy(count: Long): ByteArray {
        require(count in 1..Int.MAX_VALUE) { "an image of $count bytes does not fit in an array" }
        return reinterpret<ByteVar>().readBytes(count.toInt())
    }
}
