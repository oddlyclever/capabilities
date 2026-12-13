/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

/**
 * The `and`, `or` and `xor` of many bitmaps at once: JavaEWAH's tests of `FastAggregation` and of the many-bitmap
 * functions on its bitmap class, then fuzzed input checked against the same computation done pairwise.
 */
class AggregationTest {

    private fun bitmapsOf(vararg data: IntArray, sizeInBits: Int = 1000): List<EwahBitmap> = data.map { positions ->
        EwahBitmap().apply {
            for (p in positions) set(p)
            setSizeInBits(sizeInBits, false)
        }
    }

    private fun assertSamePositions(expected: EwahBitmap, actual: EwahBitmap) {
        assertEquals(expected.toList(), actual.toList())
        assertEquals(expected.toIntArray().toList(), actual.toIntArray().toList())
    }

    @Test
    fun oKaserBugReportJuly2013() {
        val data = arrayOf(
            intArrayOf(), intArrayOf(5, 6, 7, 8, 9), intArrayOf(1), intArrayOf(2), intArrayOf(2, 5, 7), intArrayOf(1),
            intArrayOf(2), intArrayOf(1, 6, 9), intArrayOf(1, 3, 4, 6, 8, 9), intArrayOf(1, 3, 4, 6, 8, 9),
            intArrayOf(1, 3, 6, 8, 9), intArrayOf(2, 5, 7), intArrayOf(2, 5, 7), intArrayOf(1, 3, 9), intArrayOf(3, 8, 9),
        )
        val toBeOred = bitmapsOf(*data)
        val rightCard = data.flatMap { it.toList() }.toSet().size
        assertEquals(rightCard, EwahBitmap.or(toBeOred).cardinality)
        assertEquals(rightCard, EwahBitmap.bufferedOr(toBeOred, bufferWords = 65536).cardinality)
        val container = EwahBitmap()
        FastAggregation.orToContainer(container.storage, toBeOred)
        assertEquals(rightCard, container.cardinality)
        assertEquals(rightCard, EwahBitmap.orCardinality(toBeOred))
    }

    @Test
    fun fastagg() {
        val bitmaps = bitmapsOf(intArrayOf(), intArrayOf(5, 6, 7, 8, 9), intArrayOf(1), intArrayOf(2))
        val (b0, b1, b2, b3) = bitmaps

        val or1 = EwahBitmap.bufferedOr(b0, b1, b2, b3, bufferWords = 1024)
        val or2 = EwahBitmap.or(b0, b1, b2, b3)
        val or3 = EwahBitmap.bufferedOr(bitmaps, bufferWords = 1024)
        val or4 = EwahBitmap.or(bitmaps)
        val or5 = EwahBitmap.or(bitmaps.asSequence().asIterable())
        val or6 = EwahBitmap().also { FastAggregation.orToContainer(it.storage, listOf(b0, b1, b2, b3)) }
        assertEquals(or1, or2)
        assertEquals(or2, or3)
        assertEquals(or3, or4)
        assertEquals(or4, or5)
        assertEquals(or5, or6)

        val xor1 = EwahBitmap.bufferedXor(b0, b1, b2, b3, bufferWords = 1024)
        val xor2 = EwahBitmap.xor(b0, b1, b2, b3)
        val xor3 = EwahBitmap.bufferedXor(bitmaps, bufferWords = 1024)
        val xor4 = EwahBitmap.xor(bitmaps)
        val xor5 = EwahBitmap.xor(bitmaps.asSequence().asIterable())
        // JavaEWAH writes this one with orToContainer, which agrees only because these sets are disjoint.
        val xor6 = EwahBitmap().also { FastAggregation.xorToContainer(it.storage, listOf(b0, b1, b2, b3)) }
        assertEquals(xor1, xor2)
        assertEquals(xor2, xor3)
        assertEquals(xor3, xor4)
        assertEquals(xor4, xor5)
        assertEquals(xor5, xor6)
    }

    @Test
    fun fastand() {
        val bitmaps = bitmapsOf(intArrayOf(5, 6, 7, 8, 9), intArrayOf(1, 5), intArrayOf(2, 5))
        val (b0, b1, b2) = bitmaps
        val and1 = EwahBitmap.bufferedAnd(b0, b1, b2, bufferWords = 1024)
        val and2 = EwahBitmap().also { FastAggregation.bufferedAndToContainer(it.storage, 32, listOf(b0, b1, b2)) }
        val and3 = EwahBitmap.and(b0, b1, b2)
        assertSamePositions(and1, and2)
        assertSamePositions(and2, and3)
        assertEquals(listOf(5), and3.toList())
    }

    @Test
    fun testInfiniteLoop() {
        val b1 = EwahBitmap()
        val b2 = EwahBitmap()
        val b3 = EwahBitmap()
        b3.setSizeInBits(5, false)
        b1.set(2)
        b2.set(4)
        EwahBitmap.and(b1, b2, b3)
        EwahBitmap.or(b1, b2, b3)
    }

    private fun assertAndEquals(bitmaps: List<EwahBitmap>) {
        var expected = bitmaps[0]
        for (i in 1 until bitmaps.size) expected = expected and bitmaps[i]
        assertEquals(expected, EwahBitmap.and(bitmaps))
    }

    private fun assertOrEquals(bitmaps: List<EwahBitmap>) {
        var expected = bitmaps[0]
        for (i in 1 until bitmaps.size) expected = expected or bitmaps[i]
        assertEquals(expected, EwahBitmap.or(bitmaps))
    }

    private fun spreadBitmaps(count: Int, howMany: Int): List<EwahBitmap> {
        val ewah = List(count) { EwahBitmap() }
        for (k in 0 until howMany) ewah[((k + 2L * k * k) % count).toInt()].set(k)
        return ewah
    }

    @Test
    fun testMultiAnd() {
        // bitmap3 has a literal word while bitmap1 and bitmap2 have a run of ones.
        var bitmap1 = EwahBitmap().apply { addEmptyWords(true, 1000) }
        var bitmap2 = EwahBitmap().apply { addEmptyWords(true, 2000) }
        var bitmap3 = ewahBitmapOf(500, 502, 504)
        assertAndEquals(listOf(bitmap1, bitmap2, bitmap3))

        bitmap1 = ewahBitmapOf(35)
        bitmap2 = ewahBitmapOf(35)
        bitmap3 = ewahBitmapOf(35)
        assertAndEquals(listOf(bitmap1, bitmap2, bitmap3))

        bitmap3.set(63)
        assertAndEquals(listOf(bitmap1, bitmap2, bitmap3))

        bitmap3.set(64)
        assertAndEquals(listOf(bitmap1, bitmap2, bitmap3))

        bitmap3.set(130)
        assertAndEquals(listOf(bitmap1, bitmap2, bitmap3))

        // The result can still be appended to.
        val resultBitmap = EwahBitmap.and(bitmap1, bitmap2, bitmap3)
        resultBitmap.set(131)
        bitmap1.set(131)
        assertEquals(bitmap1, resultBitmap)

        var howmany = 512
        while (howmany <= 10000) {
            val ewah = spreadBitmaps(128, howmany)
            for (k in 1..ewah.size) assertAndEquals(ewah.subList(0, k))
            howmany *= 2
        }
    }

    @Test
    fun testMultiOr() {
        // bitmap3 has a literal word while bitmap1 and bitmap2 have a run of zeros.
        val bitmap1 = ewahBitmapOf(1000)
        val bitmap2 = ewahBitmapOf(2000)
        val bitmap3 = ewahBitmapOf(500, 502, 504)
        val expected = (bitmap1 or bitmap2) or bitmap3
        assertEquals(expected, EwahBitmap.or(bitmap1, bitmap2, bitmap3))

        var howmany = 512
        while (howmany <= 10000) {
            val ewah = spreadBitmaps(128, howmany)
            for (k in 1..ewah.size) assertOrEquals(ewah.subList(0, k))
            howmany *= 2
        }
    }

    // The many-bitmap half of JavaEWAH's testMassiveAnd; the pairwise half is in EwahBitmapOperationsTest.
    @Test
    fun testMassiveAnd() {
        val ewah = spreadBitmaps(1024, 30000)
        assertTrue(EwahBitmap.and(ewah).toList().isEmpty())
    }

    // The many-bitmap half of JavaEWAH's testMassiveOr; the pairwise half is in EwahBitmapOperationsTest.
    @Test
    fun testMassiveOr() {
        var howmany = 512
        while (howmany <= 10000) {
            val ewah = spreadBitmaps(128, howmany)
            assertEquals((0 until howmany).toList(), EwahBitmap.or(ewah).toList())
            howmany *= 2
        }
    }

    private fun sizedPair(): Pair<EwahBitmap, EwahBitmap> {
        val a = ewahBitmapOf(1, 2, 3).apply { setSizeInBits(10, false) }
        val b = ewahBitmapOf(3, 4, 5).apply { setSizeInBits(10, false) }
        return a to b
    }

    @Test
    fun testSizeInBitsWithAnd() {
        val (a, b) = sizedPair()
        assertEquals(10, EwahBitmap.and(a, b).sizeInBits)
    }

    @Test
    fun testSizeInBitsWithOr() {
        val (a, b) = sizedPair()
        assertEquals(10, EwahBitmap.or(a, b).sizeInBits)
    }

    @Test
    fun testSizeInBitsWithXor() {
        val (a, b) = sizedPair()
        assertEquals(10, EwahBitmap.xor(a, b).sizeInBits)
    }

    // The many-bitmap half of JavaEWAH's PolizziTest: three bitmaps against the uncompressed bitset.
    @Test
    fun polizziMultiAndOr() {
        for (maxlength in intArrayOf(64, 128, 192, 512, 1024)) {
            val rnd = Random(maxlength)
            repeat(200) {
                val ewah = List(3) { EwahBitmap() }
                val jdk = List(3) { ReferenceBitSet() }
                val len = rnd.nextInt(maxlength)
                for (pos in 0 until len) {
                    for ((index, modulus) in intArrayOf(7, 11, 7).withIndex()) {
                        if (rnd.nextInt(modulus) == 0) {
                            ewah[index].set(pos)
                            jdk[index].set(pos)
                        }
                    }
                }
                val andJdk = jdk[0].copy().apply { and(jdk[1]); and(jdk[2]) }
                assertSameBits(andJdk, EwahBitmap.and(ewah[0], ewah[1], ewah[2]))
                assertSameBits(andJdk, EwahBitmap.and(ewah[2], ewah[1], ewah[0]))
                assertEquals(andJdk.cardinality, EwahBitmap.andCardinality(ewah[0], ewah[1], ewah[2]))
                val orJdk = jdk[0].copy().apply { or(jdk[1]); or(jdk[2]) }
                assertSameBits(orJdk, EwahBitmap.or(ewah[0], ewah[1], ewah[2]))
                assertSameBits(orJdk, EwahBitmap.or(ewah[2], ewah[1], ewah[0]))
                assertEquals(orJdk.cardinality, EwahBitmap.orCardinality(ewah[0], ewah[1], ewah[2]))
            }
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // kewah's own

    @Test
    fun oneBitmapGivesACopy() {
        val only = ewahBitmapOf(3, 70, 100_000)
        for (result in listOf(
            EwahBitmap.and(only), EwahBitmap.or(only), EwahBitmap.xor(only),
            EwahBitmap.bufferedAnd(only), EwahBitmap.bufferedOr(only), EwahBitmap.bufferedXor(only),
        )) {
            assertNotSame(only, result)
            assertEquals(only, result)
            assertEquals(only.sizeInBits, result.sizeInBits)
        }
        assertEquals(only.cardinality, EwahBitmap.andCardinality(only))
        assertEquals(only.cardinality, EwahBitmap.orCardinality(only))
    }

    @Test
    fun noBitmapsGiveAnEmptyBitmap() {
        val none = emptyList<EwahBitmap>()
        for (result in listOf(
            EwahBitmap.and(none), EwahBitmap.or(none), EwahBitmap.xor(none),
            EwahBitmap.bufferedAnd(none), EwahBitmap.bufferedOr(none), EwahBitmap.bufferedXor(none),
        )) {
            assertTrue(result.isEmpty())
            assertEquals(0, result.sizeInBits)
        }
        assertEquals(0, EwahBitmap.andCardinality(none))
        assertEquals(0, EwahBitmap.orCardinality(none))
    }

    @Test
    fun theOperandsAreLeftAsTheyWere() {
        val inputs = listOf(ewahBitmapOf(1, 2, 3), ewahBitmapOf(2, 3, 4), ewahBitmapOf(3, 4, 5_000))
        val before = inputs.map { it.serialize().toList() }
        EwahBitmap.and(inputs)
        EwahBitmap.or(inputs)
        EwahBitmap.xor(inputs)
        EwahBitmap.bufferedAnd(inputs, bufferWords = 1)
        EwahBitmap.bufferedOr(inputs, bufferWords = 1)
        EwahBitmap.bufferedXor(inputs, bufferWords = 1)
        assertEquals(before, inputs.map { it.serialize().toList() })
    }

    @Test
    fun theResultSpansTheLargestInput() {
        val inputs = listOf(
            ewahBitmapOf(1, 2).apply { setSizeInBits(70, false) },
            ewahBitmapOf(2, 3).apply { setSizeInBits(200, false) },
            ewahBitmapOf(2).apply { setSizeInBits(10, false) },
        )
        for (result in listOf(
            EwahBitmap.and(inputs), EwahBitmap.or(inputs), EwahBitmap.xor(inputs),
            EwahBitmap.bufferedAnd(inputs, bufferWords = 1), EwahBitmap.bufferedOr(inputs, bufferWords = 1),
            EwahBitmap.bufferedXor(inputs, bufferWords = 1),
        )) {
            assertEquals(200, result.sizeInBits)
        }
    }

    @Test
    fun aBufferOfNoWordsFails() {
        val (a, b) = sizedPair()
        assertKewahFailure { EwahBitmap.bufferedAnd(a, b, bufferWords = 0) }
        assertKewahFailure { EwahBitmap.bufferedOr(a, b, bufferWords = 0) }
        assertKewahFailure { EwahBitmap.bufferedXor(a, b, bufferWords = -1) }
    }

    /** Eager aggregation agrees with the same computation done pairwise, and with the uncompressed bitset. */
    @Test
    fun fuzzedAggregationAgreesWithPairwise() {
        val random = Random(20261119)
        repeat(150) { round ->
            val bitmaps = randomBitmaps(random, 1 + round % 12)
            val references = bitmaps.map { referenceOf(it) }

            val and = bitmaps.reduce { x, y -> x and y }
            val or = bitmaps.reduce { x, y -> x or y }
            val xor = bitmaps.reduce { x, y -> x xor y }
            val andRef = references.reduce { x, y -> x.copy().apply { and(y) } }
            val orRef = references.reduce { x, y -> x.copy().apply { or(y) } }
            val xorRef = references.reduce { x, y -> x.copy().apply { xor(y) } }
            // Bit lists rather than assertSameBits, whose bit-by-bit get() is quadratic on bitmaps this dense.
            assertEquals(andRef.setBits(), and.toList(), "pairwise and, round $round")
            assertEquals(orRef.setBits(), or.toList(), "pairwise or, round $round")
            assertEquals(xorRef.setBits(), xor.toList(), "pairwise xor, round $round")

            val bufferWords = intArrayOf(1, 2, 3, 64, 65536)[round % 5]
            for ((name, expected, actual) in listOf(
                Triple("and", and, EwahBitmap.and(bitmaps)),
                Triple("or", or, EwahBitmap.or(bitmaps)),
                Triple("xor", xor, EwahBitmap.xor(bitmaps)),
                Triple("bufferedAnd", and, EwahBitmap.bufferedAnd(bitmaps, bufferWords = bufferWords)),
                Triple("bufferedOr", or, EwahBitmap.bufferedOr(bitmaps, bufferWords = bufferWords)),
                Triple("bufferedXor", xor, EwahBitmap.bufferedXor(bitmaps, bufferWords = bufferWords)),
            )) {
                assertEquals(expected.toList(), actual.toList(), "$name, round $round")
                assertEquals(expected.sizeInBits, actual.sizeInBits, "$name size in bits, round $round")
            }
            assertEquals(and.cardinality, EwahBitmap.andCardinality(bitmaps), "andCardinality, round $round")
            assertEquals(or.cardinality, EwahBitmap.orCardinality(bitmaps), "orCardinality, round $round")
        }
    }
}

/**
 * [count] bitmaps of mixed shapes from [random]: sparse bits, dense stretches, long runs of set bits, and differing
 * lengths, so that runs and literal words of every kind meet one another.
 */
internal fun randomBitmaps(random: Random, count: Int): List<EwahBitmap> = List(count) {
    val bitmap = EwahBitmap()
    val span = intArrayOf(64, 100, 640, 5_000, 70_000)[random.nextInt(5)]
    var position = random.nextInt(minOf(span, 200))
    while (position < span) {
        when (random.nextInt(4)) {
            0 -> {
                val run = 1 + random.nextInt(300)
                for (p in position until minOf(span, position + run)) bitmap.set(p)
                position += run
            }
            1 -> {
                val stretch = 1 + random.nextInt(200)
                for (p in position until minOf(span, position + stretch)) if (random.nextInt(3) == 0) bitmap.set(p)
                position += stretch
            }
            else -> bitmap.set(position)
        }
        position += 1 + random.nextInt(intArrayOf(1, 8, 64, 700)[random.nextInt(4)])
    }
    if (random.nextBoolean()) bitmap.setSizeInBits(bitmap.sizeInBits + random.nextInt(300), false)
    bitmap
}

/** The reference bitset holding [bitmap]'s set bits, sized once rather than grown a bit at a time. */
internal fun referenceOf(bitmap: EwahBitmap): ReferenceBitSet = ReferenceBitSet().apply {
    bits.resize(bitmap.sizeInBits)
    for (p in bitmap.toList()) set(p)
}
