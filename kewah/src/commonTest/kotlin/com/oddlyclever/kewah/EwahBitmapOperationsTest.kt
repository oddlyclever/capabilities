/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * JavaEWAH's tests of combining bitmaps and of the size, cardinality and hash a combination keeps, checked against a
 * reference bitset where JavaEWAH used `java.util.BitSet`.
 */
class EwahBitmapOperationsTest {

    /** JavaEWAH's own `assertEquals` for two bitmaps: the same size in bits, and the same positions every way. */
    private fun assertSameBitmap(expected: EwahBitmap, actual: EwahBitmap) {
        assertEquals(expected.sizeInBits, actual.sizeInBits, "sizeInBits")
        assertSamePositions(expected, actual)
    }

    private fun assertSamePositions(expected: EwahBitmap, actual: EwahBitmap) {
        assertEquals(expected.toList(), actual.toList())
        assertEquals(expected.toList(), expected.toIntArray().toList())
        assertContentEquals(expected.toIntArray(), actual.toIntArray())
    }

    private fun bitmapPair(): Pair<EwahBitmap, EwahBitmap> {
        val a = EwahBitmap()
        val b = EwahBitmap()
        a.set(1)
        a.set(2)
        a.set(3)
        b.set(3)
        b.set(4)
        b.set(5)
        a.setSizeInBits(10, false)
        b.setSizeInBits(10, false)
        return a to b
    }

    @Test
    fun testSizeInBitsWithAnd() {
        val (a, b) = bitmapPair()
        assertEquals(10, (a and b).sizeInBits)
    }

    @Test
    fun testSizeInBitsWithAndNot() {
        val (a, b) = bitmapPair()
        assertEquals(10, (a andNot b).sizeInBits)
    }

    @Test
    fun testSizeInBitsWithOr() {
        val (a, b) = bitmapPair()
        assertEquals(10, (a or b).sizeInBits)
    }

    @Test
    fun testSizeInBitsWithXor() {
        val (a, b) = bitmapPair()
        assertEquals(10, (a xor b).sizeInBits)
    }

    @Test
    fun testDebugSetSizeInBitsTest() {
        val b = EwahBitmap()
        b.set(4)
        b.setSizeInBits(6, true)
        assertEquals(listOf(4, 5), b.toList())
        val boxed: Iterator<Int> = b.iterator()
        assertTrue(boxed.hasNext())
        assertEquals(4, boxed.next())
        assertTrue(boxed.hasNext())
        assertEquals(5, boxed.next())
        assertFalse(boxed.hasNext())
        assertEquals(listOf(4, 5), b.iterator().drain())
    }

    @Test
    fun ewahIteratorProblem() {
        val bitmap = EwahBitmap()
        for (i in 9434560..9435159) bitmap.set(i)
        val v = bitmap.toList()
        assertEquals(v, bitmap.toIntArray().toList())
        assertEquals(v, bitmap.iterator().drain())
        var k = 2
        while (k <= 1024) {
            val bitsToSet = createSortedIntArrayOfBitsToSet(k, 434455 + 5 * k)
            val ewah = EwahBitmap()
            for (i in bitsToSet) ewah.set(i)
            assertEquals(bitsToSet.toList(), ewah.toList())
            k *= 2
        }
    }

    @Test
    fun shiftTest() {
        var k = 2
        while (k <= 4096) {
            var bitsToSet = createSortedIntArrayOfBitsToSet(k, 434455 + 5 * k)
            val ewah = EwahBitmap()
            for (i in bitsToSet) ewah.set(i)
            for (b in 0 until 128) {
                val shifted = (ewah shl b).toIntArray()
                for (z in shifted.indices) assertEquals(bitsToSet[z] + b, shifted[z])
            }
            for (z in 0 until 256) ewah.set(z)
            bitsToSet = ewah.toIntArray()
            for (b in 0 until 128) {
                val shifted = (ewah shl b).toIntArray()
                for (z in shifted.indices) assertEquals(bitsToSet[z] + b, shifted[z])
            }
            k *= 2
        }
    }

    @Test
    fun ssiYanKaiTest() {
        val a = ewahBitmapOf(*(39935..40100).toList().toIntArray())
        val b = ewahBitmapOf(*((39935..39999).toList() + 270000).toIntArray())
        val aPositions = a.toList().toSet()
        val inter = EwahBitmap()
        var intersection = 0
        for (position in b.toList()) {
            if (position in aPositions) {
                inter.set(position)
                ++intersection
            }
        }
        inter.setSizeInBits(maxOf(a.sizeInBits, b.sizeInBits), false)
        val and2 = a and b
        assertEquals(inter, and2)
        assertEquals(intersection, and2.cardinality)
    }

    @Test
    fun habermaasTest() {
        val bitsetaa = ReferenceBitSet()
        val aa = EwahBitmap()
        for (v in intArrayOf(55400, 1000000, 1000128)) {
            aa.set(v)
            bitsetaa.set(v)
        }
        assertSameBits(bitsetaa, aa)
        val bitsetab = ReferenceBitSet()
        val ab = EwahBitmap()
        for (i in 4096 until 4096 + 5) {
            ab.set(i)
            bitsetab.set(i)
        }
        ab.set(99000)
        bitsetab.set(99000)
        ab.set(1000130)
        bitsetab.set(1000130)
        assertSameBits(bitsetab, ab)
        val bb = aa or ab
        val bbAnd = aa and ab
        val bbAnd2 = aa andNot ab.copy().inv()
        assertSameBitmap(bbAnd2, bbAnd)
        val bitsetbb = bitsetaa.copy().apply { or(bitsetab) }
        val bitsetbbAnd = bitsetaa.copy().apply { and(bitsetab) }
        assertSameBits(bitsetbbAnd, bbAnd)
        assertSameBits(bitsetbb, bb)
    }

    @Test
    fun testAndResultAppend() {
        val bitmap1 = EwahBitmap()
        bitmap1.set(35)
        val bitmap2 = EwahBitmap()
        bitmap2.set(35)
        bitmap2.set(130)
        val resultBitmap = bitmap1 and bitmap2
        resultBitmap.set(131)
        bitmap1.set(131)
        assertSameBitmap(bitmap1, resultBitmap)
    }

    @Test
    fun testCardinality() {
        val bitmap = EwahBitmap()
        bitmap.set(Int.MAX_VALUE - 64)
        assertEquals(1, bitmap.cardinality)
    }

    @Test
    fun testClear() {
        val bitmap = EwahBitmap()
        bitmap.set(5)
        bitmap.clear()
        bitmap.set(7)
        assertEquals(1, bitmap.cardinality)
        assertEquals(listOf(7), bitmap.toList())
        assertContentEquals(intArrayOf(7), bitmap.toIntArray())
        bitmap.clear()
        bitmap.set(5000)
        assertEquals(1, bitmap.cardinality)
        assertEquals(listOf(5000), bitmap.toList())
        assertEquals(1, bitmap.toIntArray().size)
        bitmap.set(5001)
        bitmap.set(5005)
        bitmap.set(5100)
        bitmap.set(5500)
        bitmap.clear()
        bitmap.set(5)
        bitmap.set(7)
        bitmap.set(1000)
        bitmap.set(1001)
        assertEquals(4, bitmap.cardinality)
        assertEquals(listOf(5, 7, 1000, 1001), bitmap.toList())
    }

    @Test
    fun testEWAHCompressedBitmap() {
        val zero = 0L
        val specialval = 1L or (1L shl 4) or (1L shl 63)
        val notzero = zero.inv()
        val myarray1 = EwahBitmap()
        myarray1.addWord(zero)
        myarray1.addWord(zero)
        myarray1.addWord(zero)
        myarray1.addWord(specialval)
        myarray1.addWord(specialval)
        myarray1.addWord(notzero)
        myarray1.addWord(zero)
        assertEquals(6 + 64, myarray1.toList().size)
        val myarray2 = EwahBitmap()
        myarray2.addWord(zero)
        myarray2.addWord(specialval)
        myarray2.addWord(specialval)
        myarray2.addWord(notzero)
        myarray2.addWord(zero)
        myarray2.addWord(zero)
        myarray2.addWord(zero)
        assertEquals(6 + 64, myarray2.toList().size)
        val data1 = myarray1.toList()
        val data2 = myarray2.toList()
        val logicalor = (data1.toSet() + data2.toSet()).sorted()
        val logicaland = data1.filter { it in data2 }.sorted()
        assertEquals(logicaland, (myarray1 and myarray2).toList())
        assertEquals(logicalor, (myarray1 or myarray2).toList())
        assertEquals(logicaland, (myarray2 and myarray1).toList())
        assertEquals(logicalor, (myarray2 or myarray1).toList())
        for (source in listOf(myarray1, myarray2)) {
            val x = EwahBitmap()
            for (i in source.toList()) x.set(i)
            assertEquals(source.toList(), x.toList())
            val y = EwahBitmap()
            for (i in source) y.set(i)
            assertEquals(source.toList(), y.toList())
        }
    }

    @Test
    fun testExtremeRange() {
        val n = 1024
        val myarray1 = EwahBitmap()
        for (i in 0 until n) {
            myarray1.set(Int.MAX_VALUE - 64 - n + i)
            assertEquals(i + 1, myarray1.cardinality)
            assertEquals(Int.MAX_VALUE - 64 - n, myarray1.toIntArray()[0])
        }
    }

    @Test
    fun testIntersectsMethod() {
        val bitmap = ewahBitmapOf(1)
        val bitmap2 = ewahBitmapOf(1, 11, 111, 1111111, 11111111)
        assertTrue(bitmap.intersects(bitmap2))
        assertTrue(bitmap2.intersects(bitmap))
        val bitmap3 = ewahBitmapOf(101)
        val bitmap4 = EwahBitmap()
        for (i in 0 until 100) bitmap4.set(i)
        assertFalse(bitmap3.intersects(bitmap4))
        assertFalse(bitmap4.intersects(bitmap3))
        val bitmap5 = ewahBitmapOf(0, 10, 20)
        val bitmap6 = ewahBitmapOf(1, 11, 21, 1111111, 11111111)
        assertFalse(bitmap5.intersects(bitmap6))
        assertFalse(bitmap6.intersects(bitmap5))
        bitmap5.set(21)
        assertTrue(bitmap5.intersects(bitmap6))
        assertTrue(bitmap6.intersects(bitmap5))
        val bitmap7 = ewahBitmapOf(1, 10, 20, 1111111, 11111111)
        val bitmap8 = EwahBitmap()
        for (i in 0 until 1000) if (i != 1 && i != 10 && i != 20) bitmap8.set(i)
        assertFalse(bitmap7.intersects(bitmap8))
        assertFalse(bitmap8.intersects(bitmap7))
    }

    @Test
    fun testLargeEWAHCompressedBitmap() {
        // JavaEWAH sets 11,000,000 bits; a tenth keeps the browser targets quick and still spans many run words.
        val n = 1_100_000
        val myarray1 = EwahBitmap()
        for (i in 0 until n) myarray1.set(i)
        assertEquals(n, myarray1.sizeInBits)
    }

    private fun spreadBitmaps(count: Int, howMany: Int): List<EwahBitmap> {
        val ewah = List(count) { EwahBitmap() }
        for (k in 0 until howMany) ewah[((k + 2L * k * k) % count).toInt()].set(k)
        return ewah
    }

    private fun spreadReferences(count: Int, howMany: Int): List<ReferenceBitSet> {
        val bset = List(count) { ReferenceBitSet() }
        for (k in 0 until howMany) bset[((k + 2L * k * k) % count).toInt()].set(k)
        return bset
    }

    // The many-bitmap half of JavaEWAH's test is AggregationTest.testMassiveAnd.
    @Test
    fun testMassiveAnd() {
        val ewah = spreadBitmaps(1024, 30000)
        var answer = ewah[0]
        for (k in 1 until ewah.size) answer = answer and ewah[k]
        assertTrue(answer.toList().isEmpty())
    }

    @Test
    fun testMassiveAndNot() {
        val ewah = spreadBitmaps(1024, 30000)
        var answer = ewah[0]
        var answer2 = ewah[0]
        for (k in 1 until ewah.size) {
            answer = answer andNot ewah[k]
            // JavaEWAH discards this `and`'s result. Kept here, it checks andNot against `and` with a complement, which
            // needs the complement to span answer2: inv() only complements bits below the bitmap's own size.
            val other = ewah[k].copy()
            other.setSizeInBits(maxOf(other.sizeInBits, answer2.sizeInBits), false)
            answer2 = answer2 and other.inv()
            assertSamePositions(answer, answer2)
        }
    }

    // The many-bitmap half of JavaEWAH's test is AggregationTest.testMassiveOr.
    @Test
    fun testMassiveOr() {
        val n = 128
        var howmany = 512
        while (howmany <= 10000) {
            val ewah = spreadBitmaps(n, howmany)
            val bset = spreadReferences(n, howmany)
            for (k in 0 until n) assertSameBits(bset[k], ewah[k])
            var answer = ewah[0]
            val bitsetanswer = bset[0]
            for (k in 1 until n) {
                answer = answer or ewah[k]
                bitsetanswer.or(bset[k])
                assertSameBits(bitsetanswer, answer)
            }
            var k = 0
            for (j in answer) {
                assertEquals(k, j)
                k += 1
            }
            howmany *= 2
        }
    }

    @Test
    fun testsetSizeInBits() {
        // JavaEWAH runs k to 4096; 1024 keeps the browser targets quick.
        for (k in 0 until 1024) {
            val ewah = EwahBitmap()
            ewah.setSizeInBits(k, false)
            assertEquals(k, ewah.sizeInBits)
            assertEquals(0, ewah.cardinality)
            val ewah3 = EwahBitmap()
            for (i in 0 until k) ewah3.set(i)
            assertEquals(k, ewah3.sizeInBits)
            assertEquals(k, ewah3.cardinality)
            val ewah4 = EwahBitmap()
            ewah4.setSizeInBits(k, true)
            assertEquals(k, ewah4.sizeInBits)
            assertEquals(k, ewah4.cardinality)
        }
    }

    @Test
    fun testMassiveXOR() {
        val n = 16
        val ewah = spreadBitmaps(n, 30000)
        val bset = spreadReferences(n, 30000)
        var answer = ewah[0]
        val bitsetanswer = bset[0]
        for (k in 1 until n) {
            answer = answer xor ewah[k]
            bitsetanswer.xor(bset[k])
            assertSameBits(bitsetanswer, answer)
        }
        var k = 0
        for (j in answer) {
            assertEquals(k, j)
            k += 1
        }
    }

    @Test
    fun testNot() {
        var ewah = EwahBitmap()
        for (i in 0..184) ewah.set(i)
        assertEquals(185, ewah.cardinality)
        ewah = ewah.inv()
        assertEquals(0, ewah.cardinality)
    }

    @Test
    fun testOrCardinality() {
        for (n in 0 until 1024) {
            val bitmap = EwahBitmap()
            for (i in 0 until n) bitmap.set(i)
            bitmap.set(1025)
            bitmap.set(1026)
            assertEquals(n + 2, bitmap.cardinality)
            val orbitmap = bitmap or bitmap
            assertSameBitmap(orbitmap, bitmap)
            assertEquals(n + 2, orbitmap.cardinality)
            assertEquals(n + 2, bitmap.orCardinality(EwahBitmap()))
        }
    }

    @Test
    fun testSetGet() {
        val ewcb = EwahBitmap()
        val values = intArrayOf(5, 4400, 44600, 55400, 1000000)
        for (v in values) ewcb.set(v)
        assertEquals(values.toList(), ewcb.toList())
    }

    @Test
    fun testHashCode() {
        val ewcb = ewahBitmapOf(50, 70) and ewahBitmapOf(50, 1000)
        val expectedBitmap = ewahBitmapOf(50)
        expectedBitmap.setSizeInBits(1000, false)
        assertEquals(expectedBitmap, ewcb)
        assertEquals(expectedBitmap.hashCode(), ewcb.hashCode())
        ewcb.addWord(0L.inv())
        val ewcb2 = ewcb.copy()
        ewcb2.addWord(0L)
        assertEquals(ewcb.hashCode(), ewcb2.hashCode())
    }

    private fun checkSetSizeInBits(size: Int, nextBit: Int) {
        val bitmap = EwahBitmap()
        bitmap.setSizeInBits(size, false)
        bitmap.set(nextBit)
        assertSameBits(referenceOf(listOf(nextBit)), bitmap)
    }

    @Test
    fun testSetSizeInBits() {
        checkSetSizeInBits(130, 131)
        checkSetSizeInBits(63, 64)
        checkSetSizeInBits(64, 65)
        checkSetSizeInBits(64, 128)
        checkSetSizeInBits(35, 131)
        checkSetSizeInBits(130, 400)
        checkSetSizeInBits(130, 191)
        checkSetSizeInBits(130, 192)
        val bitmap = EwahBitmap()
        bitmap.set(31)
        bitmap.setSizeInBits(130, false)
        bitmap.set(131)
        assertSameBits(referenceOf(listOf(31, 131)), bitmap)
    }

    @Test
    fun testWithParameters() {
        // JavaEWAH runs k up to 2^24, setting millions of bits; 2^17 keeps the browser targets quick.
        var k = 2
        while (k < 1 shl 17) {
            shouldSetBits(k)
            k *= 8
        }
        polizziTest(64)
        polizziTest(128)
        polizziTest(256)
    }

    @Test
    fun vanSchaikTest() {
        val totalNumBits = 32768
        val odds = 0.9
        val rand = Random(323232323)
        // JavaEWAH runs 100 rounds; 10 keep the browser targets quick.
        repeat(10) {
            var numBitsSet = 0
            val cBitMap = EwahBitmap()
            for (i in 0 until totalNumBits) {
                if (rand.nextDouble() < odds) {
                    cBitMap.set(i)
                    numBitsSet++
                }
            }
            assertEquals(numBitsSet, cBitMap.cardinality)
        }
    }

    @Test
    fun tayaraTest() {
        var offset = 64
        while (offset < (1 shl 30)) {
            val a = EwahBitmap()
            val b = EwahBitmap()
            for (k in 0 until 64) {
                a.set(offset + k)
                b.set(offset + k)
            }
            assertEquals(a, a and b)
            assertEquals(a, a or b)
            offset *= 2
        }
    }

    @Test
    fun testCloneEwahCompressedBitArray() {
        val a = EwahBitmap()
        for (bit in 410018..410023) a.set(bit)
        val b = a.copy()
        a.setSizeInBits(487123, false)
        b.setSizeInBits(487123, false)
        assertTrue(a.equals(b))
    }

    @Test
    fun copyIsIndependent() {
        val a = ewahBitmapOf(1, 2, 3)
        val b = a.copy()
        b.set(500)
        assertEquals(listOf(1, 2, 3), a.toList())
        assertEquals(listOf(1, 2, 3, 500), b.toList())
    }

    @Test
    fun testSizeInBits1() {
        var bitmap = EwahBitmap()
        bitmap.setSizeInBits(1, false)
        bitmap = bitmap.inv()
        assertEquals(1, bitmap.cardinality)
    }

    @Test
    fun testHasNextSafe() {
        val bitmap = EwahBitmap()
        bitmap.set(0)
        val it = bitmap.iterator()
        assertTrue(it.hasNext())
        assertEquals(0, it.nextInt())
    }

    @Test
    fun testHasNextSafe2() {
        val bitmap = EwahBitmap()
        bitmap.set(0)
        assertEquals(0, bitmap.iterator().nextInt())
    }

    @Test
    fun testSizeInBits2() {
        var bitmap = EwahBitmap()
        bitmap.setSizeInBits(1, true)
        bitmap = bitmap.inv()
        assertEquals(0, bitmap.cardinality)
    }

    @Test
    fun insertTest() {
        // JavaEWAH appends 2^20 literal words; 2^16 keeps the browser targets quick.
        val count = 1 shl 16
        val ewah = EwahBitmap()
        repeat(count) { ewah.addLiteralWord(0xF0L) }
        assertEquals(4 * count, ewah.cardinality)
    }

    @Test
    fun addEmptyWordsAppendsRuns() {
        val bitmap = EwahBitmap()
        bitmap.addEmptyWords(true, 2)
        bitmap.addEmptyWords(false, 1)
        bitmap.addLiteralWord(1L)
        assertEquals(4 * WORD_IN_BITS, bitmap.sizeInBits)
        assertEquals((0 until 2 * WORD_IN_BITS).toList() + (3 * WORD_IN_BITS), bitmap.toList())
    }

    private fun shouldSetBits(length: Int) {
        val bitsToSet = createSortedIntArrayOfBitsToSet(length, 434222)
        val ewah = EwahBitmap()
        for (i in bitsToSet) ewah.set(i)
        assertEquals(bitsToSet.toList(), ewah.toList())
        assertEquals(bitsToSet.size, ewah.cardinality)
    }

    // JavaEWAH draws from an unseeded random 10,000 times per length. Seeded, and 1,000 rounds, here; its many-bitmap
    // and/or checks are AggregationTest.polizziMultiAndOr.
    private fun polizziTest(maxlength: Int) {
        val rnd = Random(maxlength)
        repeat(1000) {
            val ewahBitmap1 = EwahBitmap()
            val jdkBitmap1 = ReferenceBitSet()
            val ewahBitmap2 = EwahBitmap()
            val jdkBitmap2 = ReferenceBitSet()
            val ewahBitmap3 = EwahBitmap()
            val jdkBitmap3 = ReferenceBitSet()
            val len = rnd.nextInt(maxlength)
            for (pos in 0 until len) {
                if (rnd.nextInt(7) == 0) {
                    ewahBitmap1.set(pos)
                    jdkBitmap1.set(pos)
                }
                if (rnd.nextInt(11) == 0) {
                    ewahBitmap2.set(pos)
                    jdkBitmap2.set(pos)
                }
                if (rnd.nextInt(7) == 0) {
                    ewahBitmap3.set(pos)
                    jdkBitmap3.set(pos)
                }
            }
            assertSameBits(jdkBitmap1, ewahBitmap1)
            assertSameBits(jdkBitmap2, ewahBitmap2)
            assertSameBits(jdkBitmap3, ewahBitmap3)
            assertSameBits(jdkBitmap1.copy().apply { xor(jdkBitmap2) }, ewahBitmap1 xor ewahBitmap2)
            val andRef = jdkBitmap1.copy().apply { and(jdkBitmap2) }
            assertSameBits(andRef, ewahBitmap1 and ewahBitmap2)
            assertSameBits(andRef, ewahBitmap2 and ewahBitmap1)
            assertEquals(andRef.cardinality, ewahBitmap1.andCardinality(ewahBitmap2))
            assertSameBits(jdkBitmap1.copy().apply { andNot(jdkBitmap2) }, ewahBitmap1 andNot ewahBitmap2)
            assertSameBits(jdkBitmap2.copy().apply { andNot(jdkBitmap1) }, ewahBitmap2 andNot ewahBitmap1)
            val orRef = jdkBitmap1.copy().apply { or(jdkBitmap2) }
            val orEwahBitmap = ewahBitmap1 or ewahBitmap2
            assertSameBits(orRef, orEwahBitmap)
            assertSameBits(orRef, ewahBitmap2 or ewahBitmap1)
            assertEquals(orEwahBitmap.cardinality, ewahBitmap1.orCardinality(ewahBitmap2))
        }
    }

    private companion object {
        /** JavaEWAH's TEST_BS_SIZE: positions are drawn below 64 Mi. */
        const val TEST_BS_SIZE = 8 * 8 * 1024 * 1024

        /** [size] positions drawn from [seed], sorted, without duplicates. */
        fun createSortedIntArrayOfBitsToSet(size: Int, seed: Int): IntArray {
            val random = Random(seed)
            return IntArray(size) { random.nextInt(TEST_BS_SIZE) }.sorted().distinct().toIntArray()
        }
    }
}
