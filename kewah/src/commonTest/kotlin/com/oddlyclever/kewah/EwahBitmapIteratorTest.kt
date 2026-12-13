/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * JavaEWAH's tests of reading a bitmap back: the reverse, unset and chunk iterators, composition, complement and
 * random access.
 */
class EwahBitmapIteratorTest {

    private fun range(from: Int, until: Int): List<Int> = (from until until).toList()

    private fun descending(fromInclusive: Int, downToInclusive: Int): List<Int> =
        (fromInclusive downTo downToInclusive).toList()

    @Test
    fun reverseIntIterator() {
        val positions = intArrayOf(0, 1, 2, 3, 5, 8, 13, 21)
        val bitmap = ewahBitmapOf(*positions)
        assertEquals(positions.reversed(), bitmap.reverseIterator().drain())
    }

    @Test
    fun reverseIntIteratorOverBitmapsOfOnes() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS, true)
        assertEquals(descending(WORD_IN_BITS - 1, 0), bitmap.reverseIterator().drain())
    }

    @Test
    fun reverseIntIteratorOverBitmapsOfZeros() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS, false)
        assertFalse(bitmap.reverseIterator().hasNext())
    }

    @Test
    fun reverseIntIteratorOverBitmapsOfOnesAndZeros() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS - 10, true)
        bitmap.setSizeInBits(WORD_IN_BITS, false)
        assertEquals(descending(WORD_IN_BITS - 11, 0), bitmap.reverseIterator().drain())
    }

    @Test
    fun reverseIntIteratorOverMultipleRLWs() {
        val b = ewahBitmapOf(1000, 100000, 100000 + WORD_IN_BITS)
        assertEquals(listOf(100000 + WORD_IN_BITS, 100000, 1000), b.reverseIterator().drain())
    }

    @Test
    fun reverseIntIteratorOverMixedRunningLengthWords() {
        val b = EwahBitmap()
        b.setSizeInBits(WORD_IN_BITS, true)
        b.set(WORD_IN_BITS + 5)
        assertEquals(listOf(WORD_IN_BITS + 5) + descending(WORD_IN_BITS - 1, 0), b.reverseIterator().drain())
    }

    @Test
    fun reverseIntIteratorOverConsecutiveLiteralsInSameRunningLengthWord() {
        val b = EwahBitmap()
        b.setSizeInBits(WORD_IN_BITS, true)
        b.setSizeInBits(2 * WORD_IN_BITS, false)
        b.setSizeInBits(3 * WORD_IN_BITS, true)
        b.set(3 * WORD_IN_BITS + 5)
        b.set(5 * WORD_IN_BITS - 1)
        val expected = listOf(5 * WORD_IN_BITS - 1, 3 * WORD_IN_BITS + 5) +
            descending(3 * WORD_IN_BITS - 1, 2 * WORD_IN_BITS) +
            descending(WORD_IN_BITS - 1, 0)
        assertEquals(expected, b.reverseIterator().drain())
    }

    @Test
    fun isEmpty() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(1000, false)
        assertTrue(bitmap.isEmpty())
        bitmap.set(1001)
        assertFalse(bitmap.isEmpty())
    }

    @Test
    fun issue58() {
        val bitmap = ewahBitmapOf(52344, 52344 + 9)
        val iterator = bitmap.chunkIterator()
        assertTrue(iterator.hasNext())
        assertFalse(iterator.nextBit())
        assertEquals(52344, iterator.nextLength())
        iterator.move(iterator.nextLength())
        assertTrue(iterator.hasNext())
        assertTrue(iterator.nextBit())
        assertEquals(1, iterator.nextLength())
        iterator.move(iterator.nextLength())
        assertTrue(iterator.hasNext())
        assertFalse(iterator.nextBit())
        assertEquals(8, iterator.nextLength())
        iterator.move(iterator.nextLength())
        assertTrue(iterator.hasNext())
        assertTrue(iterator.nextBit())
        assertEquals(1, iterator.nextLength())
        iterator.move(iterator.nextLength())
        assertFalse(iterator.hasNext())
    }

    @Test
    fun issue59() {
        val iter = ewahBitmapOf(243, 260, 1000).chunkIterator()
        iter.move(245)
        assertEquals(15, iter.nextLength())
    }

    @Test
    fun issue61() {
        var bitmap = EwahBitmap()
        bitmap.set(210696)
        bitmap.set(210984)
        bitmap.set(210985)
        var iter = bitmap.chunkIterator()
        iter.move(210984)
        assertEquals(2, iter.nextLength())
        bitmap = EwahBitmap()
        bitmap.set(210696)
        bitmap.set(210698)
        bitmap.set(210699)
        iter = bitmap.chunkIterator()
        iter.move(210698)
        assertEquals(2, iter.nextLength())
    }

    @Test
    fun chunkIterator() {
        val iterator = ewahBitmapOf(0, 1, 2, 3, 4, 7, 8, 9, 10).chunkIterator()
        assertTrue(iterator.hasNext())
        assertTrue(iterator.nextBit())
        assertEquals(5, iterator.nextLength())
        iterator.move(2)
        assertTrue(iterator.hasNext())
        assertTrue(iterator.nextBit())
        assertEquals(3, iterator.nextLength())
        iterator.move()
        assertTrue(iterator.hasNext())
        assertFalse(iterator.nextBit())
        assertEquals(2, iterator.nextLength())
        iterator.move(5)
        assertTrue(iterator.hasNext())
        assertTrue(iterator.nextBit())
        assertEquals(1, iterator.nextLength())
        iterator.move()
        assertFalse(iterator.hasNext())
    }

    @Test
    fun chunkIteratorOverBitmapOfZeros() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS, false)
        val iterator = bitmap.chunkIterator()
        assertTrue(iterator.hasNext())
        assertFalse(iterator.nextBit())
        assertEquals(WORD_IN_BITS, iterator.nextLength())
        iterator.move()
        assertFalse(iterator.hasNext())
    }

    @Test
    fun chunkIteratorOverBitmapOfZerosAndOnes() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS + 10, false)
        bitmap.setSizeInBits(2 * WORD_IN_BITS, true)
        val iterator = bitmap.chunkIterator()
        assertTrue(iterator.hasNext())
        assertFalse(iterator.nextBit())
        assertEquals(WORD_IN_BITS + 10, iterator.nextLength())
        iterator.move()
        assertTrue(iterator.hasNext())
        assertTrue(iterator.nextBit())
        assertEquals(WORD_IN_BITS - 10, iterator.nextLength())
        iterator.move()
        assertFalse(iterator.hasNext())
    }

    @Test
    fun chunkIteratorOverBitmapOfOnesAndZeros() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS - 10, true)
        bitmap.setSizeInBits(2 * WORD_IN_BITS, false)
        val iterator = bitmap.chunkIterator()
        assertTrue(iterator.hasNext())
        assertTrue(iterator.nextBit())
        assertEquals(WORD_IN_BITS - 10, iterator.nextLength())
        iterator.move()
        assertTrue(iterator.hasNext())
        assertFalse(iterator.nextBit())
        assertEquals(WORD_IN_BITS + 10, iterator.nextLength())
        iterator.move()
        assertFalse(iterator.hasNext())
    }

    @Test
    fun simpleCompose() {
        val bitmap1 = ewahBitmapOf(1, 3, 4)
        bitmap1.setSizeInBits(5, false)
        val bitmap2 = ewahBitmapOf(0, 2)
        val result = bitmap1.compose(bitmap2)
        assertEquals(5, result.sizeInBits)
        assertEquals(2, result.cardinality)
        assertEquals(listOf(1, 4), result.toList())
    }

    @Test
    fun composeBitmapOfOnesWithItself() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS, true)
        assertEquals(bitmap, bitmap.compose(bitmap))
    }

    @Test
    fun composeBitmapOfZerosAndOnesWithBitmapOfOnes() {
        val bitmap1 = ewahBitmapOf()
        bitmap1.setSizeInBits(WORD_IN_BITS, false)
        bitmap1.setSizeInBits(2 * WORD_IN_BITS, true)
        val bitmap2 = ewahBitmapOf()
        bitmap2.setSizeInBits(WORD_IN_BITS, true)
        assertEquals(bitmap1, bitmap1.compose(bitmap2))
    }

    @Test
    fun composeBitmapOfOnesWithBitmapOfZerosAndOnes() {
        val bitmap1 = ewahBitmapOf()
        bitmap1.setSizeInBits(2 * WORD_IN_BITS, true)
        val bitmap2 = ewahBitmapOf()
        bitmap2.setSizeInBits(WORD_IN_BITS, false)
        bitmap2.setSizeInBits(2 * WORD_IN_BITS, true)
        assertEquals(bitmap2, bitmap1.compose(bitmap2))
    }

    @Test
    fun composeBitmapWithBitmapOfZeros() {
        val bitmap1 = ewahBitmapOf(1, 3, 4, 9)
        bitmap1.setSizeInBits(WORD_IN_BITS, false)
        val bitmap2 = ewahBitmapOf()
        bitmap2.setSizeInBits(5, false)
        val result = bitmap1.compose(bitmap2)
        assertEquals(0, result.cardinality)
        assertEquals(WORD_IN_BITS, result.sizeInBits)
    }

    @Test
    fun testAstesana() {
        for (k in 5 until 256) {
            val bm = EwahBitmap()
            bm.set(1)
            bm.setSizeInBits(k, false)
            val bm1 = bm.copy().inv()
            assertEquals(k - 1, (bm1 and bm1).cardinality)
            assertEquals(0, (bm1 andNot bm1).cardinality)
            assertEquals(0, (bm1 xor bm1).cardinality)
            assertEquals(k - 1, (bm1 or bm1).cardinality)
        }
    }

    @Test
    fun testAstesana2() {
        for (k in 1 until 256) {
            var bm = EwahBitmap()
            bm.set(0)
            bm.setSizeInBits(k, false)
            val bm3 = EwahBitmap()
            bm3.set(0)
            bm3.setSizeInBits(k, false)
            bm = bm.inv().inv()
            assertContentEquals(bm3.toIntArray(), bm.toIntArray())
            assertEquals(bm3.sizeInBits, bm.sizeInBits)
            assertTrue(bm.equals(bm3))
        }
    }

    @Test
    fun inverseLeavesTheReceiverAlone() {
        val bm = ewahBitmapOf(1, 3)
        bm.setSizeInBits(5, false)
        val inverse = bm.inv()
        assertEquals(listOf(1, 3), bm.toList())
        assertEquals(listOf(0, 2, 4), inverse.toList())
    }

    @Test
    fun clearIntIterator() {
        val x = ewahBitmapOf(1, 3, 7, 8, 10)
        x.setSizeInBits(500, true)
        x.setSizeInBits(501, false)
        x.setSizeInBits(1000, true)
        x.set(1001)
        assertEquals(listOf(0, 2, 4, 5, 6, 9, 500, 1000), x.unsetIterator().drain())
    }

    @Test
    fun clearIntIteratorOverBitmapOfZeros() {
        val x = ewahBitmapOf()
        x.setSizeInBits(WORD_IN_BITS, false)
        assertEquals(range(0, WORD_IN_BITS), x.unsetIterator().drain())
    }

    @Test
    fun testGet() {
        var gap = 29
        while (gap < 10000) {
            val x = EwahBitmap()
            for (k in 0 until 100) x.set(k * gap)
            for (k in 0 until 100 * gap) {
                assertEquals(k % gap == 0, x[k], "bit $k with gap $gap")
            }
            gap *= 10
        }
    }
}
