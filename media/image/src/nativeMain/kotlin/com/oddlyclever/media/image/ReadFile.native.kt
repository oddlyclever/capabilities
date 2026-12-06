package com.oddlyclever.media.image

import kotlinx.cinterop.CPointer
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.usePinned
import platform.posix.FILE
import platform.posix.fclose
import platform.posix.ferror
import platform.posix.fread

/**
 * The whole file at [uri], a path or a `file://` URI, opened with [open]: `fopen` on Linux, and on Windows `_wfopen`,
 * which takes a path in any language where `fopen` takes only the system's code page. Shared by the targets that read
 * a file themselves rather than through an operating system image API.
 */
// Read in pieces rather than sized first with fseek and ftell: C's long, which they take and return, is 64 bits on Linux
// and 32 on Windows, and Kotlin refuses a call to either from source shared between the two. fread's size_t is 64
// bits on every target here.
@OptIn(ExperimentalForeignApi::class)
internal fun readFile(uri: String, open: (String) -> CPointer<FILE>?): Result<ByteArray> {
    val path = localPathOf(uri)
    val file = open(path) ?: return Result.failure(ImageProcessingException.SourceUnreadable(uri))
    try {
        var bytes = ByteArray(64 * 1024)
        var size = 0
        while (true) {
            if (size == bytes.size) {
                if (bytes.size == Int.MAX_VALUE) return Result.failure(ImageProcessingException.SourceUnreadable(uri))
                bytes = bytes.copyOf(minOf(Int.MAX_VALUE.toLong(), bytes.size * 2L).toInt())
            }
            val read = bytes.usePinned { fread(it.addressOf(size), 1.convert(), (bytes.size - size).convert(), file) }.toInt()
            if (read <= 0) break
            size += read
        }
        if (ferror(file) != 0) return Result.failure(ImageProcessingException.SourceUnreadable(uri))
        return Result.success(bytes.copyOf(size))
    } finally {
        fclose(file)
    }
}
