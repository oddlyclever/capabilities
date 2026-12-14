# The Serialised Format

DOC-0046 · 2026-12-13
Keywords: EWAH format, serialize, deserialize, read git bitmap, .bitmap pack index, big-endian, word count, last run-length word, bytesRead, offset, KewahException, truncated input, JavaEWAH compatible bytes

kewah serialises exactly as JavaEWAH does, big-endian:

| Bytes | Field |
|---|---|
| 4 | the size in bits, signed 32-bit |
| 4 | the number of 64-bit words, *n* |
| 8 × *n* | the words |
| 4 | the position of the last run-length word, in words |

```kotlin
val bytes: ByteArray = bitmap.serialize()
val written: Int = bitmap.serializeInto(destination, offset = 16)

val read = EwahBitmap.deserialize(source, offset = 32)
read.bitmap
read.bytesRead                        // where the next structure in source begins
```

Reading from an offset lets a bitmap be taken straight out of a larger file, such as git's `.bitmap` index, which stores several of them back to back. Truncated or malformed input fails with `KewahException`, whose `offset` says where in `source` reading failed. The functions that can throw are annotated `@Throws`, so a Swift caller gets an error rather than a crash.

Two bitmaps are equal when they have the same bits set, whatever their `sizeInBits`, so equal bitmaps may serialise to different bytes.
