package com.oddlyclever.kewah

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The examples in the module README and its knowledge-base pages, run as written, so neither can drift from the API. */
class ReadmeExamplesTest {
    @Test
    fun usingIt() {
        val evens = buildEwahBitmap { for (i in 0 until 1_000 step 2) set(i) }
        val small = ewahBitmapOf(1, 2, 3, 4, 5)

        val both = evens and small
        assertEquals(listOf(2, 4), both.toList())
        assertEquals(evens.cardinality + 3, (evens or small).cardinality)
        assertEquals(evens.cardinality - 2, (evens andNot small).cardinality)
        assertEquals(listOf(0), small.inv().toList())

        assertTrue(4 in both)
        assertFalse(both[3])
        assertEquals(2, both.cardinality)
        assertEquals(2, both.firstSetBit)
        assertEquals(-1, EwahBitmap().firstSetBit)

        val descending = mutableListOf<Int>()
        val reverse = small.reverseIterator()
        while (reverse.hasNext()) descending += reverse.nextInt()
        assertEquals(listOf(5, 4, 3, 2, 1), descending)
        val unset = small.unsetIterator()
        assertEquals(0, unset.nextInt())
        assertFalse(unset.hasNext())

        assertEquals(2, evens.andCardinality(small))
        assertEquals(listOf(11, 12, 13, 14, 15), (small shl 10).toList())
        assertEquals(small, small.copy())
    }

    @Test
    fun appendingWords() {
        val bitmap = EwahBitmap()
        bitmap.addEmptyWords(false, 1_000)
        bitmap.addLiteralWord(0b1011L)
        bitmap.addWord(-1L)
        assertEquals(64_000, bitmap.firstSetBit)
        assertEquals(3 + 64, bitmap.cardinality)
        assertEquals(64_000 + 128, bitmap.sizeInBits)
    }

    @Test
    fun positionsOutsideTheRangeFail() {
        assertFailsWith<KewahException> { EwahBitmap().set(-1) }
        assertFailsWith<KewahException> { EwahBitmap().set(Int.MAX_VALUE - 63) }
    }

    @Test
    fun theUncompressedBitset() {
        val bits = mutableBitSetOf(1, 3, 5)
        bits[7] = true
        bits.andAssign(mutableBitSetOf(3, 7))
        assertEquals(listOf(3, 7), bits.toList())
        assertEquals(7, bits.nextSetBit(4))
        assertEquals(-1, bits.nextSetBit(8))
    }

    @Test
    fun manyBitmapsAtOnce() {
        val a = ewahBitmapOf(1, 2, 3, 100)
        val b = ewahBitmapOf(2, 3, 4, 100)
        val c = ewahBitmapOf(3, 4, 5, 100)

        assertEquals(listOf(3, 100), EwahBitmap.and(a, b, c).toList())
        assertEquals(listOf(1, 2, 3, 4, 5, 100), EwahBitmap.or(listOf(a, b, c)).toList())
        assertEquals(listOf(1, 3, 5, 100), EwahBitmap.xor(a, b, c).toList())
        assertEquals(listOf(2, 3, 4, 100), EwahBitmap.threshold(2, a, b, c).toList())
        assertEquals(2, EwahBitmap.andCardinality(a, b, c))
        assertEquals(6, EwahBitmap.orCardinality(a, b, c))

        val bitmaps = listOf(a, b, c)
        assertEquals(EwahBitmap.or(bitmaps), EwahBitmap.bufferedOr(bitmaps, bufferWords = 4_096))
    }

    @Test
    fun lazilyOverCursors() {
        val a = ewahBitmapOf(1, 2, 3, 100)
        val b = ewahBitmapOf(2, 3, 4, 100)
        val c = ewahBitmapOf(3, 4, 5, 100)
        val cursor = IteratingRlw.and(
            IteratingRlw.or(a.iteratingRlw(), b.iteratingRlw()),
            c.iteratingRlw(),
        )
        val seen = mutableListOf<Int>()
        for (bit in cursor) seen += bit
        assertEquals(listOf(3, 4, 100), seen)

        assertEquals(128, c.iteratingRlw().toEwahBitmap().sizeInBits)
        assertEquals(4, c.iteratingRlw().cardinality())
        assertEquals(c.inv(), c.iteratingRlw().inv().toEwahBitmap().also { it.setSizeInBitsWithinLastWord(c.sizeInBits) })
    }

    @Test
    fun serialisingFromAnOffset() {
        val bitmap = ewahBitmapOf(1, 1_000, 100_000)
        val destination = ByteArray(16 + bitmap.serializedSizeInBytes + 8)
        val written = bitmap.serializeInto(destination, offset = 16)
        assertEquals(bitmap.serializedSizeInBytes, written)

        val read = EwahBitmap.deserialize(destination, offset = 16)
        assertEquals(bitmap, read.bitmap)
        assertEquals(written, read.bytesRead)

        val failure = assertFailsWith<KewahException> { EwahBitmap.deserialize(destination.copyOf(20), offset = 16) }
        assertTrue(failure.offset != null)
    }
}
