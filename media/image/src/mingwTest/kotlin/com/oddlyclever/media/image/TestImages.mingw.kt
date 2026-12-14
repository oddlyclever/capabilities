package com.oddlyclever.media.image

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.toKString
import kotlinx.cinterop.wcstr
import platform.posix._wfopen
import platform.posix.getenv

@OptIn(ExperimentalForeignApi::class)
private val images = BundledTestImages(StbCodec, getenv("TEMP")?.toKString()?.trimEnd('\\', '/') ?: ".") { path, mode ->
    _wfopen(path.wcstr, mode.wcstr)
}

actual suspend fun awaitSkia() = Unit

actual suspend fun writeTestImage(width: Int, height: Int, alpha: Int): String =
    images.write(images.gradient(width, height, alpha), "png")

actual fun missingSource(): String = images.path("media-image-missing.png")

actual suspend fun notAnImage(): String = images.write("not an image".encodeToByteArray(), "png")

actual val tellsUnreadableFromUndecodable: Boolean = true

actual suspend fun twoToneImage(width: Int, height: Int, jpeg: Boolean): ByteArray = images.twoTone(width, height, jpeg)

actual suspend fun writeSource(bytes: ByteArray, jpeg: Boolean): String = images.write(bytes, if (jpeg) "jpg" else "png")

actual fun pixelAt(encoded: ByteArray, x: Int, y: Int): Int? = images.pixelAt(encoded, x, y)
