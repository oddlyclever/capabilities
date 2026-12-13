package com.oddlyclever.kewah.javaewah

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Every call jgit's bitmap code makes on JavaEWAH, in the shape it makes it, with nothing imported but this package.
 *
 * It is here to be compiled: a change to kewah's API that breaks code ported from jgit fails the build. Read against jgit
 * 00c6528f1 (8.0.0-SNAPSHOT); the class each shape comes from is named beside it. Both read and write one bitmap after
 * another, where jgit has a stream that keeps its own place and a port has an offset.
 */
class JgitCallShapesTest {
    /** `BitmapIndexImpl.ones`: the first [sizeInBits] bits, word by word. */
    private fun ones(sizeInBits: Int): EWAHCompressedBitmap {
        val mask = EWAHCompressedBitmap()
        mask.addStreamOfEmptyWords(true, sizeInBits / EWAHCompressedBitmap.WORD_IN_BITS)
        val remaining = sizeInBits % EWAHCompressedBitmap.WORD_IN_BITS
        if (remaining > 0) mask.addWord((1L shl remaining) - 1, remaining)
        return mask
    }

    private fun positions(bitmap: EWAHCompressedBitmap): List<Int> {
        val found = mutableListOf<Int>()
        val i: IntIterator = bitmap.intIterator()
        while (i.hasNext()) found += i.next()
        return found
    }

    @Test
    fun wordsAreAppendedOneAtATimeAndInRuns() {
        // The bitset that `BitSet.toEWAHCompressedBitmap` compresses.
        val words = longArrayOf(0, 0, 5, 0, -1, 1)
        val compressed = EWAHCompressedBitmap(words.size)
        var runningEmptyWords = 0
        var lastNonEmptyWord = 0L
        for (word in words) {
            if (word == 0L) {
                runningEmptyWords++
                continue
            }
            if (lastNonEmptyWord != 0L) compressed.addWord(lastNonEmptyWord)
            if (runningEmptyWords > 0) {
                compressed.addStreamOfEmptyWords(false, runningEmptyWords)
                runningEmptyWords = 0
            }
            lastNonEmptyWord = word
        }
        compressed.addWord(lastNonEmptyWord, 64 - lastNonEmptyWord.countLeadingZeroBits())
        assertEquals(listOf(128, 130) + (256..319) + 320, positions(compressed))
        assertEquals(321, compressed.sizeInBits())
    }

    @Test
    fun bitmapsAreCombined() {
        // `BitmapIndexImpl.ComboBitset` and `CompressedBitmap`.
        val bitmap = EWAHCompressedBitmap()
        for (position in 0 until 200 step 3) bitmap.set(position)
        val other = ones(100)
        assertEquals((0 until 100 step 3).toList(), positions(bitmap.and(other)))
        assertEquals((102 until 200 step 3).toList(), positions(bitmap.andNot(ones(100))))
        assertEquals(100 + 33, bitmap.or(other).cardinality())
        assertEquals(66 + 33, bitmap.xor(other).cardinality())
        val dynamic: IntIterator = bitmap.andNot(ones(100)).intIterator()
        assertEquals(102, dynamic.next())
        assertTrue(bitmap.get(3))
        assertFalse(bitmap.get(4))
        bitmap.clear(3)
        assertFalse(bitmap.get(3))
        var first = -1
        for (position in bitmap) if (position > 0) { first = position; break }
        assertEquals(6, first)
    }

    @Test
    fun bitmapsStoredAsTheDifferenceFromAnotherAreRead() {
        // `BasePackBitmapIndex.StoredBitmap.getBitmapWithoutCaching`.
        val base = EWAHCompressedBitmap.bitmapOf(1, 2, 3)
        val stored: Any = base.xor(EWAHCompressedBitmap.bitmapOf(2, 70))
        var out = EWAHCompressedBitmap.bitmapOf(2, 70)
        if (stored is EWAHCompressedBitmap) {
            out = out.xor(stored)
            out.trim()
            assertTrue(stored.sizeInBytes() > 0)
        }
        assertEquals(listOf(1, 2, 3), positions(out))
    }

    @Test
    fun bitmapsAreWrittenAndReadOneAfterAnother() {
        // `PackBitmapIndexWriterV1.writeBitmap` and `PackBitmapIndexV1.readBitmap`, which the file has four of in a row.
        val types = listOf(ones(70), EWAHCompressedBitmap.bitmapOf(5, 900), EWAHCompressedBitmap(), ones(64))
        val file = ByteArray(types.sumOf { it.serializedSizeInBytes() })
        var written = 0
        for (bitmap in types) written += bitmap.serialize(file, written)
        assertEquals(file.size, written)

        var read = 0
        for (expected in types) {
            val bitmap = EWAHCompressedBitmap()
            read += bitmap.deserialize(file, read)
            assertEquals(expected, bitmap)
            assertEquals(expected.sizeInBits(), bitmap.sizeInBits())
        }
        assertEquals(file.size, read)
    }

    @Test
    fun aBitmapIsMovedToANewPack() {
        // `PackBitmapIndexRemapper.getBitmap`.
        val old = EWAHCompressedBitmap.bitmapOf(0, 2, 9)
        val newPositions = IntArray(10) { 9 - it }
        val inflated = BitSet(newPositions.size)
        val i: IntIterator = old.intIterator()
        while (i.hasNext()) inflated.set(newPositions[i.next()])
        val moved = EWAHCompressedBitmap()
        val set: IntIterator = inflated.intIterator()
        while (set.hasNext()) moved.set(set.next())
        moved.trim()
        assertEquals(listOf(0, 7, 9), positions(moved))
    }
}
