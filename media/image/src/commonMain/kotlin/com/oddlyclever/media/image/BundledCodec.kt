package com.oddlyclever.media.image

import com.oddlyclever.media.webp.RgbaPixels
import com.oddlyclever.media.webp.encodeToWebp
import kotlin.math.floor
import kotlin.math.roundToInt

/**
 * An image as straight (not premultiplied) RGBA, four bytes a pixel, rows packed with no padding. Not media-webp's
 * [RgbaPixels], which refuses anything larger than a WebP may be: a source here can be a panorama far wider than that,
 * and only becomes small enough once it is downsized.
 */
internal class Raster(val width: Int, val height: Int, val bytes: ByteArray) {
    init {
        require(width > 0 && height > 0 && bytes.size.toLong() >= width.toLong() * height * 4) {
            "${bytes.size} bytes cannot hold $width × $height pixels"
        }
    }
}

/**
 * The codec a target without one in its operating system bundles, for [compressWithBundledCodec]: decoding to straight
 * RGBA and encoding JPEG and PNG. Each returns null, or throws, when it cannot. WebP is always media-webp's.
 */
internal interface BundledCodec {
    fun decode(encoded: ByteArray): Raster?
    fun encodeJpeg(pixels: Raster, quality: Int): ByteArray?
    fun encodePng(pixels: Raster): ByteArray?
}

/**
 * Everything [ImageProcessor.compressImage] does on a target that decodes to raw pixels: downsize, stand upright from
 * the source's EXIF, check alpha, encode and add the metadata asked for. The pixel work is here, in common code, so the
 * targets that use it agree with each other and it is tested on every target; only [codec] is theirs.
 */
internal fun compressWithBundledCodec(
    encoded: ByteArray,
    source: String,
    format: ImageFormat,
    maxDimension: Int,
    quality: Int,
    keepMetadata: Boolean,
    codec: BundledCodec,
): Result<ProcessedImage> {
    val decoded = try {
        codec.decode(encoded)
    } catch (e: Exception) {
        return Result.failure(ImageProcessingException.DecodeFailed(source, e))
    } ?: return Result.failure(ImageProcessingException.DecodeFailed(source))

    val exif = SourceExifReader.read(encoded)
    // The bounding box applies to the image as it is shown, but a quarter turn does not change its longest side, so
    // the stored pixels can be made smaller first and turned after, which is the cheaper order.
    val scale = minOf(1.0, maxDimension.toDouble() / maxOf(decoded.width, decoded.height))
    val width = (decoded.width * scale).roundToInt().coerceAtLeast(1)
    val height = (decoded.height * scale).roundToInt().coerceAtLeast(1)
    val pixels = upright(downscale(decoded, width, height), exif.orientation)

    if (!format.supportsAlpha && pixels.hasNonOpaquePixels()) {
        return Result.failure(ImageProcessingException.AlphaNotRepresentable(format))
    }

    val bytes = try {
        when (format) {
            ImageFormat.Webp -> RgbaPixels(pixels.width, pixels.height, pixels.bytes).encodeToWebp(quality)
            ImageFormat.Jpeg -> codec.encodeJpeg(pixels, quality.coerceIn(1, 100))
            ImageFormat.Png -> codec.encodePng(pixels)
        }
    } catch (e: Exception) {
        return Result.failure(ImageProcessingException.EncodeFailed(format, e))
    }
    if (bytes == null || bytes.isEmpty()) return Result.failure(ImageProcessingException.EncodeFailed(format))

    val withMetadata = embedMetadata(bytes, format, if (keepMetadata) exif.metadata else null)
    return Result.success(
        ProcessedImage(bytes = withMetadata, contentType = format.contentType, width = pixels.width, height = pixels.height),
    )
}

/**
 * [source] made [width] by [height], no larger than it was, by averaging every source pixel each result pixel covers,
 * weighted by how much of it is covered. Averaging rather than sampling, so a large reduction keeps detail it would
 * otherwise alias away. Colour is averaged weighted by alpha, so a transparent pixel's colour does not bleed into its
 * neighbours.
 */
internal fun downscale(source: Raster, width: Int, height: Int): Raster {
    if (width == source.width && height == source.height) return source
    require(width <= source.width && height <= source.height) { "downscale only makes smaller: $width × $height" }

    val columns = coverage(source.width, width)
    val rows = coverage(source.height, height)
    val src = source.bytes

    // Across first: each row of the source to `width` premultiplied pixels.
    val across = FloatArray(width * source.height * 4)
    for (y in 0 until source.height) {
        val rowStart = y * source.width * 4
        for (x in 0 until width) {
            var r = 0f; var g = 0f; var b = 0f; var a = 0f
            val span = columns[x]
            for (i in span.indices) {
                val p = rowStart + span.first[i] * 4
                val alpha = (src[p + 3].toInt() and 0xff) * span.second[i]
                r += (src[p].toInt() and 0xff) * alpha
                g += (src[p + 1].toInt() and 0xff) * alpha
                b += (src[p + 2].toInt() and 0xff) * alpha
                a += alpha
            }
            val o = (y * width + x) * 4
            across[o] = r; across[o + 1] = g; across[o + 2] = b; across[o + 3] = a
        }
    }

    // Then down, and back to straight alpha.
    val out = ByteArray(width * height * 4)
    for (y in 0 until height) {
        val span = rows[y]
        for (x in 0 until width) {
            var r = 0f; var g = 0f; var b = 0f; var a = 0f
            for (i in span.indices) {
                val p = (span.first[i] * width + x) * 4
                val w = span.second[i]
                r += across[p] * w; g += across[p + 1] * w; b += across[p + 2] * w; a += across[p + 3] * w
            }
            val o = (y * width + x) * 4
            if (a > 0f) {
                out[o] = (r / a).roundToInt().coerceIn(0, 255).toByte()
                out[o + 1] = (g / a).roundToInt().coerceIn(0, 255).toByte()
                out[o + 2] = (b / a).roundToInt().coerceIn(0, 255).toByte()
            }
            out[o + 3] = a.roundToInt().coerceIn(0, 255).toByte()
        }
    }
    return Raster(width, height, out)
}

/** A run of source indices and their weights, which sum to one. */
private typealias Span = Pair<IntArray, FloatArray>

private val Span.indices: IntRange get() = first.indices

/** For each of [to] result pixels along one axis, the [from] source pixels it covers and how much of each. */
private fun coverage(from: Int, to: Int): Array<Span> {
    val step = from.toDouble() / to
    return Array(to) { i ->
        val start = i * step
        val end = minOf(from.toDouble(), (i + 1) * step)
        val first = floor(start).toInt()
        val last = minOf(from - 1, kotlin.math.ceil(end).toInt() - 1)
        val count = last - first + 1
        val sources = IntArray(count) { first + it }
        val weights = FloatArray(count) { k ->
            val s = first + k
            ((minOf(end, s + 1.0) - maxOf(start, s.toDouble())) / (end - start)).toFloat()
        }
        sources to weights
    }
}

/**
 * [pixels] turned and mirrored to stand upright from EXIF [orientation], 1 to 8; 1 and anything unknown is returned as
 * it is. Orientations 5 to 8 swap width and height. The same turns as [uprightTransform], done on the pixels rather
 * than drawn.
 */
internal fun upright(pixels: Raster, orientation: Int): Raster {
    if (orientation !in 2..8) return pixels
    val w = pixels.width
    val h = pixels.height
    val swaps = orientation >= 5
    val outW = if (swaps) h else w
    val outH = if (swaps) w else h
    val out = ByteArray(outW * outH * 4)
    for (y in 0 until h) {
        for (x in 0 until w) {
            // Where the stored pixel (x, y) lands in the upright image, as (column, row).
            val at = when (orientation) {
                2 -> y * outW + (w - 1 - x)
                3 -> (h - 1 - y) * outW + (w - 1 - x)
                4 -> (h - 1 - y) * outW + x
                5 -> x * outW + y
                6 -> x * outW + (h - 1 - y)
                7 -> (w - 1 - x) * outW + (h - 1 - y)
                else -> (w - 1 - x) * outW + y // 8
            }
            val from = (y * w + x) * 4
            pixels.bytes.copyInto(out, at * 4, from, from + 4)
        }
    }
    return Raster(outW, outH, out)
}

/** True if any pixel is not fully opaque. */
internal fun Raster.hasNonOpaquePixels(): Boolean {
    for (i in 3 until width * height * 4 step 4) if (bytes[i] != (-1).toByte()) return true
    return false
}

/**
 * The local path a `file://` URI names, with its percent-escapes decoded, or [uri] itself when it is a path already.
 * A Windows URI's drive, `file:///C:/photos/a.jpg`, becomes `C:/photos/a.jpg`, which Windows accepts as it is.
 */
internal fun localPathOf(uri: String): String {
    if (!uri.startsWith("file:")) return uri
    // file:///path and file:/path both name a local file; file://host/path names one on another machine, kept whole
    // after the scheme so it fails to open rather than being read from somewhere else.
    var path = uri.removePrefix("file:")
    if (path.startsWith("///")) path = path.substring(2) else if (path.startsWith("//localhost/")) path = path.substring(11)
    // /C:/... on Windows: the slash before the drive letter is the URI's, not the path's.
    if (path.length >= 3 && path[0] == '/' && path[2] == ':' && path[1].isLetter()) path = path.substring(1)
    return percentDecoded(path)
}

private fun percentDecoded(text: String): String {
    if ('%' !in text) return text
    val out = ArrayList<Byte>(text.length)
    var i = 0
    while (i < text.length) {
        val c = text[i]
        if (c == '%' && i + 2 <= text.lastIndex) {
            val hex = text.substring(i + 1, i + 3).toIntOrNull(16)
            if (hex != null) { out += hex.toByte(); i += 3; continue }
        }
        c.toString().encodeToByteArray().forEach { out += it }
        i++
    }
    return out.toByteArray().decodeToString()
}
