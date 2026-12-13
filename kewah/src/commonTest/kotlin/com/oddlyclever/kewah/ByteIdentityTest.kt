package com.oddlyclever.kewah

import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * kewah writes JavaEWAH's bytes: a fixed corpus, and every pairwise operation over it, serialises to the bytes JavaEWAH
 * 1.2.3 wrote for it, recorded in [CorpusFixture]. Each serialised bitmap also reads back to the same bits.
 */
class ByteIdentityTest {
    private fun fnv1a64(bytes: ByteArray): Long {
        var h = -0x340d631b7bdddcdbL
        for (b in bytes) {
            h = h xor (b.toLong() and 0xff)
            h *= 0x100000001b3L
        }
        return h
    }

    private fun positionsHash(bitmap: EwahBitmap): Int {
        var h = 1
        for (position in bitmap) h = 31 * h + position
        return h
    }

    private fun assertMatches(expected: CorpusFixture.Expected, bitmap: EwahBitmap, what: String) {
        val bytes = bitmap.serialize()
        assertEquals(expected.byteCount, bytes.size, "$what byte count")
        assertEquals(expected.bytesHash, fnv1a64(bytes), "$what bytes")
        assertEquals(expected.sizeInBits, bitmap.sizeInBits, "$what size in bits")
        assertEquals(expected.positionsHash, positionsHash(bitmap), "$what positions")

        val read = EwahBitmap.deserialize(bytes)
        assertEquals(bytes.size, read.bytesRead, "$what bytes read")
        assertEquals(expected.positionsHash, positionsHash(read.bitmap), "$what positions read back")
    }

    @Test
    fun corpusSerialisesToJavaEwahsBytes() {
        val corpus = CorpusFixture.build()
        assertEquals(CorpusFixture.bitmaps.size, corpus.size)
        for ((index, bitmap) in corpus.withIndex()) {
            assertMatches(CorpusFixture.bitmaps[index], bitmap, "bitmap $index")
            assertEquals(bitmap.serializedSizeInBytes, CorpusFixture.bitmaps[index].byteCount, "bitmap $index size")
        }
    }

    @Test
    fun operationsSerialiseToJavaEwahsBytes() {
        val corpus = CorpusFixture.build()
        for ((index, expected) in CorpusFixture.operations.withIndex()) {
            val a = corpus[index]
            val b = corpus[index + 1]
            assertMatches(expected[0], a and b, "and $index")
            assertMatches(expected[1], a or b, "or $index")
            assertMatches(expected[2], a xor b, "xor $index")
            assertMatches(expected[3], a andNot b, "andNot $index")
        }
    }
}
