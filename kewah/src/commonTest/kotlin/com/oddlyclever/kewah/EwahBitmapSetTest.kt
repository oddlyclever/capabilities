/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * JavaEWAH's tests of building a bitmap: setting bits in increasing, decreasing and shuffled order, and growing it with
 * [EwahBitmap.setSizeInBits].
 */
class EwahBitmapSetTest {

    /** Asserts that [bitmap] iterates exactly [expected], ascending. */
    private fun assertIterates(expected: List<Int>, bitmap: EwahBitmap) {
        assertEquals(expected, bitmap.iterator().drain())
    }

    private fun range(from: Int, until: Int): List<Int> = (from until until).toList()

    @Test
    fun setOutOfOrderStressTest() {
        val random = Random(516)
        val n = 10 * WORD_IN_BITS
        repeat(100) {
            val positions = range(0, n).shuffledWith(random)
            val bitmap = ewahBitmapOf()
            for (position in positions) bitmap.set(position)
            assertIterates(range(0, n), bitmap)
            assertEquals(WORD_IN_BITS / 8, bitmap.sizeInBytes)
        }
    }

    @Test
    fun setOutOfOrder() {
        for (positions in setOutOfOrderPositions) {
            val bitmap = ewahBitmapOf()
            for (position in positions) {
                bitmap.set(position)
                assertTrue(position in bitmap.toList())
            }
            assertIterates(range(0, positions.size), bitmap)
            assertEquals(WORD_IN_BITS / 8, bitmap.sizeInBytes)
        }
    }

    @Test
    fun setBitsInDecreasingOrder() {
        val positions = intArrayOf(0, 1, 2, 3, 5, 8, 13, 21)
        val bitmap = ewahBitmapOf()
        for (i in positions.indices.reversed()) bitmap.set(positions[i])
        assertIterates(positions.toList(), bitmap)
    }

    @Test
    fun setBitsInDecreasingOrderWithWordPrefix() {
        val bitmap = ewahBitmapOf()
        bitmap.set(10)
        bitmap.setSizeInBits(WORD_IN_BITS, false)
        bitmap.set(WORD_IN_BITS + 10)
        bitmap.set(WORD_IN_BITS + 5)
        assertIterates(listOf(10, WORD_IN_BITS + 5, WORD_IN_BITS + 10), bitmap)
    }

    @Test
    fun setBitsInDecreasingOrderWithWordPrefixOfOnes() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS, true)
        bitmap.set(WORD_IN_BITS + 10)
        bitmap.set(WORD_IN_BITS + 5)
        assertIterates(range(0, WORD_IN_BITS) + listOf(WORD_IN_BITS + 5, WORD_IN_BITS + 10), bitmap)
    }

    @Test
    fun setBitsInDecreasingOrderWithWordPrefixOfZeros() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS, false)
        bitmap.set(WORD_IN_BITS + 10)
        bitmap.set(WORD_IN_BITS + 5)
        assertIterates(listOf(WORD_IN_BITS + 5, WORD_IN_BITS + 10), bitmap)
    }

    @Test
    fun setBitInWordOfZeros() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS, false)
        bitmap.set(WORD_IN_BITS / 2)
        assertIterates(listOf(WORD_IN_BITS / 2), bitmap)
    }

    @Test
    fun setBitInWordsOfZerosWithWordPrefix() {
        val bitmap = ewahBitmapOf()
        bitmap.set(0)
        bitmap.setSizeInBits(3 * WORD_IN_BITS, false)
        bitmap.set(WORD_IN_BITS * 3 / 2)
        assertIterates(listOf(0, WORD_IN_BITS * 3 / 2), bitmap)
    }

    @Test
    fun setUniqueClearBit() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS / 2, true)
        bitmap.setSizeInBits(WORD_IN_BITS / 2 + 1, false)
        bitmap.setSizeInBits(WORD_IN_BITS, true)
        bitmap.set(WORD_IN_BITS / 2)
        assertIterates(range(0, WORD_IN_BITS), bitmap)
        assertEquals(WORD_IN_BITS / 8, bitmap.sizeInBytes)
    }

    @Test
    fun setUniqueClearBitWithWordPrefix() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS / 2, true)
        bitmap.setSizeInBits(WORD_IN_BITS, false)
        bitmap.setSizeInBits(WORD_IN_BITS + WORD_IN_BITS / 2, true)
        bitmap.setSizeInBits(WORD_IN_BITS + WORD_IN_BITS / 2 + 1, false)
        bitmap.setSizeInBits(2 * WORD_IN_BITS, true)
        bitmap.set(WORD_IN_BITS + WORD_IN_BITS / 2)
        assertIterates(range(0, WORD_IN_BITS / 2) + range(WORD_IN_BITS, 2 * WORD_IN_BITS), bitmap)
        assertEquals(3 * WORD_IN_BITS / 8, bitmap.sizeInBytes)
    }

    @Test
    fun setUniqueClearBitWithWordSuffix() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS / 2, true)
        bitmap.setSizeInBits(WORD_IN_BITS / 2 + 1, false)
        bitmap.setSizeInBits(WORD_IN_BITS + 1, true)
        bitmap.setSizeInBits(2 * WORD_IN_BITS, false)
        bitmap.set(WORD_IN_BITS / 2)
        assertIterates(range(0, WORD_IN_BITS + 1), bitmap)
        assertEquals(2 * WORD_IN_BITS / 8, bitmap.sizeInBytes)
    }

    @Test
    fun setUniqueClearBitWithWordPrefixAndWordSuffix() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS - 1, false)
        bitmap.setSizeInBits(WORD_IN_BITS + WORD_IN_BITS / 2, true)
        bitmap.setSizeInBits(WORD_IN_BITS + WORD_IN_BITS / 2 + 1, false)
        bitmap.setSizeInBits(2 * WORD_IN_BITS + 1, true)
        bitmap.setSizeInBits(3 * WORD_IN_BITS, false)
        bitmap.trim()
        bitmap.set(WORD_IN_BITS + WORD_IN_BITS / 2)
        assertIterates(range(WORD_IN_BITS - 1, 2 * WORD_IN_BITS + 1), bitmap)
        assertEquals(4 * WORD_IN_BITS / 8, bitmap.sizeInBytes)
    }

    @Test
    fun setUniqueClearBitWithWordPrefixOfZeros() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS, false)
        bitmap.setSizeInBits(WORD_IN_BITS + WORD_IN_BITS / 2, true)
        bitmap.setSizeInBits(WORD_IN_BITS + WORD_IN_BITS / 2 + 1, false)
        bitmap.setSizeInBits(2 * WORD_IN_BITS, true)
        bitmap.set(WORD_IN_BITS + WORD_IN_BITS / 2)
        assertIterates(range(WORD_IN_BITS, 2 * WORD_IN_BITS), bitmap)
        assertEquals(2 * WORD_IN_BITS / 8, bitmap.sizeInBytes)
    }

    @Test
    fun setUniqueClearBitWithWordPrefixOfOnes() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS, true)
        bitmap.setSizeInBits(WORD_IN_BITS + WORD_IN_BITS / 2, true)
        bitmap.setSizeInBits(WORD_IN_BITS + WORD_IN_BITS / 2 + 1, false)
        bitmap.setSizeInBits(2 * WORD_IN_BITS, true)
        bitmap.set(WORD_IN_BITS + WORD_IN_BITS / 2)
        assertIterates(range(0, 2 * WORD_IN_BITS), bitmap)
        assertEquals(WORD_IN_BITS / 8, bitmap.sizeInBytes)
    }

    @Test
    fun setUniqueClearBitWithWordSuffixOfZeros() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS / 2, true)
        bitmap.setSizeInBits(WORD_IN_BITS / 2 + 1, false)
        bitmap.setSizeInBits(WORD_IN_BITS, true)
        bitmap.setSizeInBits(2 * WORD_IN_BITS, false)
        bitmap.set(WORD_IN_BITS / 2)
        assertIterates(range(0, WORD_IN_BITS), bitmap)
        assertEquals(2 * WORD_IN_BITS / 8, bitmap.sizeInBytes)
    }

    @Test
    fun setUniqueClearBitWithWordSuffixOfOnes() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS / 2, true)
        bitmap.setSizeInBits(WORD_IN_BITS / 2 + 1, false)
        bitmap.setSizeInBits(2 * WORD_IN_BITS, true)
        bitmap.set(WORD_IN_BITS / 2)
        assertIterates(range(0, 2 * WORD_IN_BITS), bitmap)
        assertEquals(WORD_IN_BITS / 8, bitmap.sizeInBytes)
    }

    @Test
    fun setUniqueClearBitWithWordSuffixAndWordSuffixOfOnes() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS / 2, true)
        bitmap.setSizeInBits(WORD_IN_BITS / 2 + 1, false)
        bitmap.setSizeInBits(WORD_IN_BITS, true)
        bitmap.setSizeInBits(WORD_IN_BITS + WORD_IN_BITS / 2, false)
        bitmap.setSizeInBits(2 * WORD_IN_BITS, true)
        bitmap.setSizeInBits(3 * WORD_IN_BITS, true)
        bitmap.set(WORD_IN_BITS / 2)
        assertIterates(range(0, WORD_IN_BITS) + range(WORD_IN_BITS * 3 / 2, 3 * WORD_IN_BITS), bitmap)
        assertEquals(3 * WORD_IN_BITS / 8, bitmap.sizeInBytes)
    }

    @Test
    fun setUniqueClearBitWithWordPrefixAndSuffixOfOnes() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS + WORD_IN_BITS / 2, true)
        bitmap.setSizeInBits(WORD_IN_BITS + WORD_IN_BITS / 2 + 1, false)
        bitmap.setSizeInBits(3 * WORD_IN_BITS, true)
        bitmap.set(WORD_IN_BITS + WORD_IN_BITS / 2)
        assertIterates(range(0, 3 * WORD_IN_BITS), bitmap)
        assertEquals(WORD_IN_BITS / 8, bitmap.sizeInBytes)
    }

    @Test
    fun setUniqueClearBitWithWordPrefixAndWordSuffixOfOnes() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS - 1, false)
        bitmap.setSizeInBits(2 * WORD_IN_BITS - 1, true)
        bitmap.setSizeInBits(2 * WORD_IN_BITS, false)
        bitmap.setSizeInBits(3 * WORD_IN_BITS, true)
        bitmap.set(2 * WORD_IN_BITS - 1)
        assertIterates(range(WORD_IN_BITS - 1, 3 * WORD_IN_BITS), bitmap)
        assertEquals(3 * WORD_IN_BITS / 8, bitmap.sizeInBytes)
    }

    @Test
    fun setInIncreasingOrderStressTest() {
        val bitmap = ewahBitmapOf()
        for (i in 0 until 10 * WORD_IN_BITS) {
            bitmap.set(i)
            assertIterates(range(0, i + 1), bitmap)
        }
    }

    // JavaEWAH compared the two bitmaps' internal buffers word by word; the serialised bytes carry the same words.
    @Test
    fun compareSetAndSetSizeInBits() {
        val bitmap1 = ewahBitmapOf()
        for (i in WORD_IN_BITS / 2 until WORD_IN_BITS) bitmap1.set(i)
        for (i in WORD_IN_BITS * 3 / 2 until WORD_IN_BITS * 2) bitmap1.set(i)
        val bitmap2 = ewahBitmapOf()
        bitmap2.setSizeInBits(WORD_IN_BITS / 2, false)
        bitmap2.setSizeInBits(WORD_IN_BITS, true)
        bitmap2.setSizeInBits(WORD_IN_BITS * 3 / 2, false)
        bitmap2.setSizeInBits(WORD_IN_BITS * 2, true)
        assertEquals(bitmap1, bitmap2)
        assertContentEquals(bitmap1.serialize(), bitmap2.serialize())
    }

    @Test
    fun compareSetAndSetSizeInBits2() {
        val bitmap1 = ewahBitmapOf()
        for (i in 0 until WORD_IN_BITS / 2) bitmap1.set(i)
        for (i in WORD_IN_BITS until WORD_IN_BITS * 3 / 2) bitmap1.set(i)
        val bitmap2 = ewahBitmapOf()
        bitmap2.setSizeInBits(WORD_IN_BITS / 2, true)
        bitmap2.setSizeInBits(WORD_IN_BITS, false)
        bitmap2.setSizeInBits(WORD_IN_BITS * 3 / 2, true)
        assertEquals(bitmap1, bitmap2)
        assertContentEquals(bitmap1.serialize(), bitmap2.serialize())
    }

    @Test
    fun setSizeInBitsStressTest() {
        // JavaEWAH runs i and j over ten words each; two words keep the browser targets quick and still cross words.
        val words = 2
        for (i in 0 until words * WORD_IN_BITS) {
            for (j in i until i + words * WORD_IN_BITS) {
                for (a in listOf(true, false)) {
                    for (b in listOf(true, false)) {
                        val bitmap = ewahBitmapOf()
                        bitmap.setSizeInBits(i, a)
                        bitmap.setSizeInBits(j, b)
                        val expected = (if (a) range(0, i) else emptyList()) + (if (b) range(i, j) else emptyList())
                        assertIterates(expected, bitmap)
                    }
                }
            }
        }
    }

    @Test
    fun setSizeInBits() {
        val bitmap = ewahBitmapOf()
        bitmap.setSizeInBits(WORD_IN_BITS / 2, true)
        bitmap.setSizeInBits(WORD_IN_BITS, false)
        bitmap.setSizeInBits(WORD_IN_BITS + WORD_IN_BITS / 2, true)
        assertIterates(range(0, WORD_IN_BITS / 2) + range(WORD_IN_BITS, WORD_IN_BITS + WORD_IN_BITS / 2), bitmap)
    }

    @Test
    fun positionOutOfRangeFails() {
        val bitmap = ewahBitmapOf()
        assertKewahFailure { bitmap.set(-1) }
        assertKewahFailure { bitmap.set(Int.MAX_VALUE - WORD_IN_BITS + 1) }
        assertKewahFailure { bitmap.clear(-1) }
        assertKewahFailure { bitmap[-1] = true }
    }

    @Test
    fun operatorSetAndContains() {
        val bitmap = ewahBitmapOf()
        bitmap[70] = true
        bitmap[3] = true
        bitmap[70] = false
        assertTrue(3 in bitmap)
        assertTrue(70 !in bitmap)
        assertEquals(listOf(3), bitmap.toList())
    }

    @Test
    fun buildersMatch() {
        val built = buildEwahBitmap {
            set(1)
            set(64)
            set(1000)
        }
        assertEquals(ewahBitmapOf(1, 64, 1000), built)
        assertEquals(ewahBitmapOf(1000, 1, 64), built)
    }
}
