/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** JavaEWAH's regression tests for reported issues, shifting, cardinalities and compressed sizes. */
class EwahBitmapIssuesTest {

    @Test
    fun issue77() {
        var main = EwahBitmap()
        main = main shl 64
        main.set(63132)
        assertEquals(63132, main.iterator().nextInt())
        var other = EwahBitmap()
        other.set(100)
        other = other shl 64
        other.clear(62514)
        assertEquals(100 + 64, other.iterator().nextInt())
    }

    @Test
    fun issue72a() {
        val main = EwahBitmap()
        var other = EwahBitmap()
        main.clear(70583)
        other = other xor main
        other.set(43013)
        other = other xor main
        assertEquals(43013, other.iterator().nextInt())
        assertEquals(43013, other.reverseIterator().nextInt())
    }

    @Test
    fun issue72b() {
        val main = EwahBitmap()
        var other = EwahBitmap()
        main.set(33209)
        other = other and main
        other = other xor main
        val i = other.iterator()
        assertTrue(i.hasNext())
        assertEquals(33209, i.nextInt())
    }

    @Test
    fun issue72c() {
        var main = EwahBitmap()
        var other = EwahBitmap()
        main = main and other
        other.clear(96836)
        main = main andNot other
        main = main and other
        main.set(96118)
        other = other and main
        other = other or main
        assertEquals(96118, other.reverseIterator().nextInt())
    }

    @Test
    fun issue68() {
        val one = EwahBitmap()
        var other = EwahBitmap()
        one.set(18308)
        other.set(24608)
        other = other and one
        assertEquals(-1, other.firstSetBit)
        other.set(82764)
        assertEquals(other.iterator().nextInt(), other.firstSetBit)
    }

    @Test
    fun issue73() {
        val main = EwahBitmap()
        var other = EwahBitmap()
        main.clear(10684)
        other = other andNot main
        other = other or main
        EwahBitmap() or other
    }

    @Test
    fun issue74() {
        var main = EwahBitmap()
        var other = EwahBitmap()
        main = main or other
        other.set(7036)
        main.set(44002)
        other = other and main
        other = other or main
        assertEquals(44002, other.iterator().nextInt())
    }

    @Test
    fun issue70() {
        var one = EwahBitmap()
        var other = EwahBitmap()
        one.set(16627)
        other.set(52811)
        other = other and one
        one = one andNot other
        one.set(16039)
        other.set(78669)
        other = other or one
        one = one and other
        other = other andNot one
        assertEquals(78669, other.iterator().nextInt())
        assertEquals(78669, other.firstSetBit)
    }

    @Test
    fun shiftByWordSizeBits() {
        val positions = intArrayOf(10, 11, 12, 13)
        val bm1 = ewahBitmapOf(*positions)
        val bm2 = bm1 shl WORD_IN_BITS
        val bm3 = ewahBitmapOf()
        for (pos in positions) bm3.set(pos + WORD_IN_BITS)
        assertEquals(bm3, bm2)
    }

    @Test
    fun shiftbug001() {
        val bm1 = ewahBitmapOf(10, 11, 12, 13)
        val bm3 = bm1 or (bm1 shl 1)
        assertEquals(ewahBitmapOf(10, 11, 12, 13, 14), bm3)
    }

    @Test
    fun shiftbug002() {
        val bm1 = ewahBitmapOf(10, 11, 12, 13, 63)
        val bm3 = bm1 or (bm1 shl 1)
        assertEquals(ewahBitmapOf(10, 11, 12, 13, 14, 63, 64), bm3)
    }

    @Test
    fun shiftbug003() {
        val bm1 = ewahBitmapOf(10, 11, 12, 13, 62)
        val bm3 = bm1 or (bm1 shl 1)
        assertEquals(ewahBitmapOf(10, 11, 12, 13, 14, 62, 63), bm3)
    }

    @Test
    fun shiftbug004() {
        val bm1 = ewahBitmapOf(10, 11, 12, 13, 64)
        val bm3 = bm1 or (bm1 shl 1)
        assertEquals(ewahBitmapOf(10, 11, 12, 13, 14, 64, 65), bm3)
    }

    @Test
    fun negativeShiftFails() {
        assertKewahFailure { ewahBitmapOf(1, 2, 3) shl -1 }
    }

    // JavaEWAH's example(), without its ByteBuffer part; its threshold part is ThresholdTest.example.
    @Test
    fun example() {
        val ewahBitmap1 = ewahBitmapOf(0, 2, 55, 64, 1 shl 30)
        val ewahBitmap2 = ewahBitmapOf(1, 3, 64, 1 shl 30)
        assertEquals(listOf(0, 1, 2, 3, 55, 64, 1 shl 30), (ewahBitmap1 or ewahBitmap2).toList())
        assertEquals(listOf(64, 1 shl 30), (ewahBitmap1 and ewahBitmap2).toList())
        assertEquals(listOf(0, 1, 2, 3, 55), (ewahBitmap1 xor ewahBitmap2).toList())
        val ewahBitmap3 = ewahBitmapOf(5, 55, 1 shl 30)
        val ewahBitmap4 = ewahBitmapOf(4, 66, 1 shl 30)
        assertEquals(listOf(1 shl 30), EwahBitmap.and(ewahBitmap1, ewahBitmap2, ewahBitmap3, ewahBitmap4).toList())
        val restored = EwahBitmap.deserialize(ewahBitmap1.serialize()).bitmap
        assertEquals(ewahBitmap1, restored)
    }

    @Test
    fun issue54() {
        val bm = EwahBitmap()
        for (i in 1500 until 1600) bm.set(i)
        for (i in 1500 until 1535) bm.clear(i)
        bm.clear(1535)
        assertFalse(bm.isEmpty())
    }

    @Test
    fun xorCardinality() {
        val b1 = ewahBitmapOf(0, 1, 2, 3, 5, 8, 13, 21, 34, 55, 89)
        val b2 = ewahBitmapOf(0, 1, 2, 3, 5, 8, 13, 21, 34, 55, 89, 144, 233, 377, 610)
        assertEquals(4, b1.xorCardinality(b2))
    }

    @Test
    fun andNotCardinality() {
        val b = ewahBitmapOf(0, 1, 2, 3, 5, 8, 13, 21, 34, 55, 89)
        assertEquals(0, b.andNotCardinality(b))
    }

    @Test
    fun getFirstSetBit() {
        val b = ewahBitmapOf()
        assertEquals(-1, b.firstSetBit)
        b.set(0)
        assertEquals(0, b.firstSetBit)
        b.clear()
        b.setSizeInBits(WORD_IN_BITS, false)
        b.setSizeInBits(2 * WORD_IN_BITS, true)
        assertEquals(WORD_IN_BITS, b.firstSetBit)
    }

    @Test
    fun clearStressTest() {
        val random = Random(77)
        val n = 10 * WORD_IN_BITS
        repeat(100) {
            val setPositions = (0 until n).toList().shuffledWith(random)
            val clearPositions = (0 until n).toList().shuffledWith(random)
            val bitmap = ewahBitmapOf()
            for (i in 0 until n) {
                bitmap.set(setPositions[i])
                bitmap.clear(clearPositions[i])
            }
            for (i in 0 until n) bitmap.clear(i)
            assertEquals(0, bitmap.cardinality)
            assertEquals(WORD_IN_BITS / 8, bitmap.sizeInBytes)
        }
    }

    @Test
    fun clear() {
        val bitmap = ewahBitmapOf(0, 1, 3, 199, 666)
        assertEquals(667, bitmap.sizeInBits)
        bitmap.clear(900)
        assertEquals(901, bitmap.sizeInBits)
        assertNoneSet(bitmap, 667, 901)
        assertTrue(bitmap[199])
        bitmap.clear(199)
        assertFalse(bitmap[199])
    }

    @Test
    fun equalToSelf() {
        val ewahBitmap = ewahBitmapOf(0, 2, 55, 64, 1 shl 30)
        assertTrue(ewahBitmap.equals(ewahBitmap))
    }

    @Test
    fun notEqualTo() {
        val b1 = ewahBitmapOf(0, 1, 2, 3, 5, 8, 13, 21, 34, 55, 89)
        val b2 = ewahBitmapOf(0, 1, 2, 3, 5, 8, 13, 21, 34, 55, 89, 144, 233, 377, 610)
        assertFalse(b1.equals(b2))
    }

    @Test
    fun safeSerialization() {
        val ewahBitmap = ewahBitmapOf(0, 2, 55, 64, 1 shl 30)
        val bytes = ewahBitmap.serialize()
        val restored = EwahBitmap.deserialize(bytes)
        assertEquals(ewahBitmap, restored.bitmap)
        assertEquals(bytes.size, restored.bytesRead)
        assertEquals(ewahBitmap.serializedSizeInBytes, restored.bitmap.serializedSizeInBytes)
        assertEquals(ewahBitmap.serializedSizeInBytes, bytes.size)
    }

    @Test
    fun andCompressedSize() {
        val b1 = ewahBitmapOf()
        val b2 = ewahBitmapOf()
        b1.set(0)
        b1.set(WORD_IN_BITS)
        b2.set(1)
        b2.set(WORD_IN_BITS + 1)
        assertEquals(2 * WORD_IN_BITS / 8, (b1 and b2).sizeInBytes)
    }

    @Test
    fun orCompressedSize() {
        val b1 = ewahBitmapOf()
        val b2 = ewahBitmapOf()
        b1.set(0)
        b1.set(WORD_IN_BITS)
        b2.setSizeInBits(1, false)
        b2.setSizeInBits(WORD_IN_BITS, true)
        assertEquals(2 * WORD_IN_BITS / 8, (b1 or b2).sizeInBytes)
    }

    @Test
    fun xorCompressedSize() {
        val b1 = ewahBitmapOf()
        val b2 = ewahBitmapOf()
        b1.set(0)
        b1.set(WORD_IN_BITS)
        b2.setSizeInBits(1, false)
        b2.setSizeInBits(WORD_IN_BITS, true)
        assertEquals(2 * WORD_IN_BITS / 8, (b1 xor b2).sizeInBytes)
    }

    @Test
    fun andNotCompressedSize() {
        val b1 = ewahBitmapOf()
        b1.set(0)
        b1.set(WORD_IN_BITS)
        assertEquals(2 * WORD_IN_BITS / 8, (b1 andNot b1).sizeInBytes)
    }

    @Test
    fun testBug091() {
        val v1 = "0000000000000000000000000000000000000000000000000000000000111101"
        val v2 = "0000000000000000001111011111111111111111111111111110001111000000"
        var bm1 = strToBitmap(v1)
        val bm2 = strToBitmap(v2)
        bm1 = bm1 and bm2
        val bm = EwahBitmap()
        bm.setSizeInBits(bm1.sizeInBits, false)
        assertEquals(0, bm1.cardinality)
        assertEquals(bm.sizeInBits, bm1.sizeInBits)
        assertTrue(bm.equals(bm1))
    }

    private fun strToBitmap(str: String): EwahBitmap {
        val bm = EwahBitmap()
        for (i in str.indices) if (str[i] == '1') bm.set(i)
        bm.setSizeInBits(str.length, false)
        return bm
    }

    @Test
    fun testBug090() {
        val bm = EwahBitmap()
        bm.setSizeInBits(8, false)
        var bm1 = bm.copy().inv()
        bm1 = bm1 and bm
        assertEquals(0, bm.cardinality)
        assertEquals(0, bm1.cardinality)
        assertEquals(bm.sizeInBits, bm1.sizeInBits)
        assertTrue(bm.equals(bm1))
    }

    @Test
    fun testBug090b() {
        val bm1 = EwahBitmap()
        bm1.setSizeInBits(8, false)
        val bm2 = EwahBitmap()
        bm2.setSizeInBits(64, false)
        val bm3 = EwahBitmap()
        assertTrue(bm1.equals(bm2))
        assertTrue(bm2.equals(bm1))
        assertTrue(bm2.equals(bm3))
        assertTrue(bm3.equals(bm2))
        assertTrue(bm1.equals(bm3))
        assertTrue(bm3.equals(bm1))
    }

    @Test
    fun testBug090c() {
        val bm1 = EwahBitmap()
        bm1.setSizeInBits(8, false)
        val bm2 = EwahBitmap()
        bm2.setSizeInBits(64, false)
        val bm3 = EwahBitmap()
        assertEquals(bm1.hashCode(), bm2.hashCode())
        assertEquals(bm3.hashCode(), bm2.hashCode())
    }

    @Test
    fun jugovacTest() {
        val bm1 = EwahBitmap(1)
        bm1.set(1)
        val bm2 = EwahBitmap(0)
        bm1.andCardinality(bm2)
    }
}
