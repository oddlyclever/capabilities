package com.oddlyclever.kewah

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals

/** kewah reads the EWAH bitmaps in a pack bitmap written by C git to the bits JavaEWAH reads from it. */
class GitBitmapFixtureTest {
    private val bytes = GitBitmapFixture.bytes

    private fun int32(at: Int): Int =
        ((bytes[at].toInt() and 0xff) shl 24) or ((bytes[at + 1].toInt() and 0xff) shl 16) or
            ((bytes[at + 2].toInt() and 0xff) shl 8) or (bytes[at + 3].toInt() and 0xff)

    private fun positionsHash(bitmap: EwahBitmap): Int {
        var h = 1
        for (position in bitmap) h = 31 * h + position
        return h
    }

    @Test
    fun headerIsGitsBitmapFormat() {
        assertContentEquals("BITM".encodeToByteArray(), bytes.copyOfRange(0, 4))
        assertEquals(GitBitmapFixture.ENTRY_COUNT, int32(8))
    }

    @Test
    fun readsEveryBitmapToWhatJavaEwahReads() {
        // Signature, version, flags, entry count and the pack's SHA-1.
        var offset = 4 + 2 + 2 + 4 + 20

        for ((index, expected) in GitBitmapFixture.typeBitmaps.withIndex()) {
            val read = EwahBitmap.deserialize(bytes, offset)
            assertEquals(expected.first, read.bitmap.sizeInBits, "type bitmap $index size in bits")
            assertEquals(expected.second.flatMap { it.toList() }, read.bitmap.toList(), "type bitmap $index bits")
            offset += read.bytesRead
        }

        for ((index, expected) in GitBitmapFixture.entries.withIndex()) {
            assertEquals(expected[0], int32(offset), "entry $index object position")
            assertEquals(expected[1], bytes[offset + 4].toInt() and 0xff, "entry $index XOR offset")
            assertEquals(expected[2], bytes[offset + 5].toInt() and 0xff, "entry $index flags")
            val read = EwahBitmap.deserialize(bytes, offset + 6)
            assertEquals(expected[3], read.bitmap.sizeInBits, "entry $index size in bits")
            assertEquals(expected[4], read.bitmap.cardinality, "entry $index cardinality")
            assertEquals(expected[5], positionsHash(read.bitmap), "entry $index positions")
            offset += 6 + read.bytesRead
        }

        // Only the file's own 20-byte checksum follows the last entry.
        assertEquals(bytes.size - 20, offset)
    }

    @Test
    fun rewritesEachBitmapToTheBytesGitWrote() {
        var offset = 4 + 2 + 2 + 4 + 20
        repeat(4) {
            val read = EwahBitmap.deserialize(bytes, offset)
            assertContentEquals(bytes.copyOfRange(offset, offset + read.bytesRead), read.bitmap.serialize())
            offset += read.bytesRead
        }
    }
}
