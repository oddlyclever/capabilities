package com.oddlyclever.media.image

import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.posix.FILE
import platform.posix.SEEK_END
import platform.posix.SEEK_SET
import platform.posix.fclose
import platform.posix.fread
import platform.posix.fseek
import platform.posix.ftell

/**
 * The whole file at [uri], a path or a `file://` URI, opened with [open]: `fopen` on Linux, and on Windows `_wfopen`,
 * which takes a path in any language where `fopen` takes only the system's code page. Shared by the targets that read
 * a file themselves rather than through an operating system image API.
 */
@OptIn(ExperimentalForeignApi::class)
internal fun readFile(uri: String, open: (String) -> CPointer<FILE>?): Result<ByteArray> {
    val path = localPathOf(uri)
    val file = open(path) ?: return Result.failure(ImageProcessingException.SourceUnreadable(uri))
    try {
        if (fseek(file, 0, SEEK_END) != 0) return Result.failure(ImageProcessingException.SourceUnreadable(uri))
        val size = ftell(file).toLong()
        if (size < 0 || size > Int.MAX_VALUE) return Result.failure(ImageProcessingException.SourceUnreadable(uri))
        if (fseek(file, 0, SEEK_SET) != 0) return Result.failure(ImageProcessingException.SourceUnreadable(uri))
        val bytes = ByteArray(size.toInt())
        if (bytes.isNotEmpty()) {
            val read = bytes.usePinned { fread(it.addressOf(0), 1.convert(), bytes.size.convert(), file) }
            if (read.toLong() != size) return Result.failure(ImageProcessingException.SourceUnreadable(uri))
        }
        return Result.success(bytes)
    } finally {
        fclose(file)
    }
}
