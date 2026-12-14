/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The threshold function, "set in at least *k* of these bitmaps": JavaEWAH's `ThresholdFuncBitmapTest` and the threshold
 * part of its `example()`, then fuzzed input checked against a direct count over the uncompressed bitset.
 */
class ThresholdTest {

    @Test
    fun basictest() {
        val ewah1 = ewahBitmapOf(1, 53, 110, 1000, 1201, 50000)
        val ewah2 = ewahBitmapOf(1, 100, 1000, 1100, 1200, 31416, 50001)
        val ewah3 = ewahBitmapOf(1, 110, 1000, 1101, 1200, 1201, 31416, 31417)

        assertEquals(ewah1, EwahBitmap.threshold(1, ewah1))
        assertEquals(ewah2, EwahBitmap.threshold(1, ewah2))
        assertEquals(ewah3, EwahBitmap.threshold(1, ewah3))
        assertEquals(ewah1, EwahBitmap.threshold(2, ewah1, ewah1))
        assertEquals(ewah2, EwahBitmap.threshold(2, ewah2, ewah2))
        assertEquals(ewah3, EwahBitmap.threshold(2, ewah3, ewah3))

        val zero = EwahBitmap()
        assertEquals(zero, EwahBitmap.threshold(2, ewah1))
        assertEquals(zero, EwahBitmap.threshold(2, ewah2))
        assertEquals(zero, EwahBitmap.threshold(2, ewah3))
        assertEquals(zero, EwahBitmap.threshold(4, ewah1, ewah2, ewah3))

        assertEquals(EwahBitmap.or(ewah1, ewah2, ewah3), EwahBitmap.threshold(1, ewah1, ewah2, ewah3))
        assertEquals(EwahBitmap.and(ewah1, ewah2, ewah3), EwahBitmap.threshold(3, ewah1, ewah2, ewah3))
        assertEquals(
            EwahBitmap.or(ewah1 and ewah2, ewah1 and ewah3, ewah2 and ewah3),
            EwahBitmap.threshold(2, ewah1, ewah2, ewah3),
        )
    }

    // The threshold part of JavaEWAH's example(), which prints the result; checked here.
    @Test
    fun example() {
        val ewahBitmap1 = ewahBitmapOf(0, 2, 55, 64, 1 shl 30)
        val ewahBitmap2 = ewahBitmapOf(1, 3, 64, 1 shl 30)
        val ewahBitmap3 = ewahBitmapOf(5, 55, 1 shl 30)
        val ewahBitmap4 = ewahBitmapOf(4, 66, 1 shl 30)
        assertEquals(listOf(55, 64, 1 shl 30), EwahBitmap.threshold(2, ewahBitmap1, ewahBitmap2, ewahBitmap3, ewahBitmap4).toList())
    }

    // ---------------------------------------------------------------------------------------------------------------
    // kewah's own

    @Test
    fun theResultSpansTheLargestInput() {
        val inputs = listOf(
            ewahBitmapOf(1, 2).apply { setSizeInBits(70, false) },
            ewahBitmapOf(2, 3).apply { setSizeInBits(200, false) },
        )
        assertEquals(200, EwahBitmap.threshold(1, inputs).sizeInBits)
        assertEquals(200, EwahBitmap.threshold(2, inputs).sizeInBits)
    }

    @Test
    fun noBitmapsGiveAnEmptyBitmap() {
        assertTrue(EwahBitmap.threshold(1, emptyList()).isEmpty())
    }

    @Test
    fun aMinimumOfNoneSetsEveryBitInRange() {
        val inputs = listOf(ewahBitmapOf(3).apply { setSizeInBits(100, false) }, ewahBitmapOf(70))
        assertEquals((0 until 100).toList(), EwahBitmap.threshold(0, inputs).toList())
    }

    /** The threshold agrees with counting, position by position, how many of the uncompressed bitsets hold it. */
    @Test
    fun fuzzedThresholdAgreesWithADirectCount() {
        val random = Random(20261121)
        repeat(150) { round ->
            val bitmaps = randomBitmaps(random, 1 + round % 12)
            val bitsets = bitmaps.map { bitmap -> mutableBitSetOf(*bitmap.toIntArray()) }
            val span = bitmaps.maxOf { it.sizeInBits }
            val counts = IntArray(span)
            for (bits in bitsets) for (position in bits) counts[position]++

            for (minimum in 1..bitmaps.size + 1) {
                val expected = (0 until span).filter { counts[it] >= minimum }
                val actual = EwahBitmap.threshold(minimum, bitmaps)
                assertEquals(expected, actual.toList(), "minimum $minimum, round $round")
                assertEquals(span, actual.sizeInBits, "size in bits, minimum $minimum, round $round")
            }
        }
    }
}
