/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * JavaEWAH's tests of its uncompressed bitset and the immutable view over it. JavaEWAH built the view over serialised
 * bytes in a ByteBuffer or a memory-mapped file; here it is built over the bitset's words.
 */
class BitSetTest {

    private fun toImmutableBitSet(b: BitSet): ImmutableBitSet {
        val view = ImmutableBitSet(LongArray(b.wordCount) { b.word(it) })
        assertTrue(view.equals(b))
        return view
    }

    private fun countOf(iterator: IntIterator): Int {
        var count = 0
        while (iterator.hasNext()) {
            iterator.nextInt()
            count++
        }
        return count
    }

    @Test
    fun simpleImmuExample() {
        val bitmap1 = toImmutableBitSet(mutableBitSetOf(0, 2, 55, 64, 512))
        val bitmap2 = toImmutableBitSet(mutableBitSetOf(1, 3, 64, 512))
        assertEquals(5, bitmap1.cardinality)
        assertEquals(4, bitmap2.cardinality)
        assertNotEquals(bitmap1.hashCode(), bitmap2.hashCode())
        assertEquals(bitmap1.cardinality, countOf(bitmap1.iterator()))
        assertEquals(bitmap1.wordCount * 64 - bitmap1.cardinality, countOf(bitmap1.unsetIterator()))
    }

    // JavaEWAH's simpleExample, without its DataOutput round trip of the bitset.
    @Test
    fun simpleExample() {
        val bitmap1 = mutableBitSetOf(0, 2, 55, 64, 512)
        val bitmap2 = mutableBitSetOf(1, 3, 64, 512)
        bitmap1.trim()
        bitmap2.trim()
        assertTrue(bitmap1.intersects(bitmap2))
        assertNotEquals(bitmap1.hashCode(), bitmap2.hashCode())

        val orbitmap = bitmap1.copy()
        val orcard = bitmap1.orCardinality(bitmap2)
        orbitmap.orAssign(bitmap2)
        assertEquals(orcard, orbitmap.cardinality)
        assertEquals(listOf(0, 1, 2, 3, 55, 64, 512), orbitmap.toList())

        val andbitmap = bitmap1.copy()
        val andcard = bitmap1.andCardinality(bitmap2)
        andbitmap.andAssign(bitmap2)
        assertEquals(andcard, andbitmap.cardinality)
        assertEquals(listOf(64, 512), andbitmap.toList())

        val xorbitmap = bitmap1.copy()
        val xorcard = bitmap1.xorCardinality(bitmap2)
        xorbitmap.xorAssign(bitmap2)
        assertEquals(xorcard, xorbitmap.cardinality)
        assertEquals(listOf(0, 1, 2, 3, 55), xorbitmap.toList())

        val andnotbitmap = bitmap1.copy()
        val andnotcard = bitmap1.andNotCardinality(bitmap2)
        andnotbitmap.andNotAssign(bitmap2)
        assertEquals(andnotcard, andnotbitmap.cardinality)
        assertEquals(listOf(0, 2, 55), andnotbitmap.toList())

        val view = ImmutableBitSet(LongArray(bitmap1.wordCount) { bitmap1.word(it) })
        assertTrue(view.equals(bitmap1))

        assertEquals(bitmap1.cardinality, countOf(bitmap1.iterator()))
        assertEquals(bitmap1.wordCount * 64 - bitmap1.cardinality, countOf(bitmap1.unsetIterator()))
        bitmap1.clear()
        assertEquals(0, bitmap1.cardinality)
    }

    @Test
    fun testFlipRanges() {
        val n = 256
        for (end in 1 until n) {
            for (start in 0 until end) {
                val bs1 = MutableBitSet(n)
                for (k in start until end) bs1.flip(k)
                val bs2 = MutableBitSet(n)
                bs2.flip(start, end)
                assertEquals(end - start, bs2.cardinality)
                assertEquals(bs1, bs2)
            }
        }
    }

    @Test
    fun testSetRanges() {
        val n = 256
        for (end in 1 until n) {
            for (start in 0 until end) {
                val bs1 = MutableBitSet(n)
                for (k in start until end) bs1.set(k)
                val bs2 = MutableBitSet(n)
                bs2.set(start, end)
                assertEquals(bs1, bs2)
            }
        }
    }

    @Test
    fun testClearRanges() {
        val n = 256
        for (end in 1 until n) {
            for (start in 0 until end) {
                val bs1 = MutableBitSet(n)
                bs1.set(0, n)
                for (k in start until end) bs1.clear(k)
                val bs2 = MutableBitSet(n)
                bs2.set(0, n)
                bs2.clear(start, end)
                assertEquals(bs1, bs2)
            }
        }
    }

    // JavaEWAH's serializationExample, without the file and the memory map: the view is checked against its source.
    @Test
    fun immutableViewMatchesItsSource() {
        val bitmap = mutableBitSetOf(0, 2, 55, 64, 512)
        val view = ImmutableBitSet(LongArray(bitmap.wordCount) { bitmap.word(it) })
        assertTrue(view.equals(bitmap))
        assertEquals(bitmap.sizeInBits, view.sizeInBits)
        assertEquals(bitmap.isEmpty(), view.isEmpty())
        for (k in 0..512) assertEquals(bitmap[k], view[k], "bit $k")
        assertTrue(view.toMutableBitSet().equals(bitmap))
        val t = MutableBitSet()
        t.resize(view.sizeInBits)
        for (i in view) t.set(i)
        assertTrue(t.equals(bitmap))
    }

    @Test
    fun setValueAndContains() {
        val bits = MutableBitSet(128)
        bits[5] = true
        bits[70] = true
        bits[5] = false
        assertFalse(5 in bits)
        assertTrue(70 in bits)
        assertEquals(listOf(70), bits.toList())
    }

    @Test
    fun setRangeWithValue() {
        val bits = MutableBitSet(128)
        bits.set(10, 20, true)
        bits.set(12, 15, false)
        assertEquals((10 until 12).toList() + (15 until 20).toList(), bits.toList())
    }

    @Test
    fun nextSetAndUnsetBitWithinTheFirstWord() {
        val bits = mutableBitSetOf(3, 5)
        assertEquals(3, bits.nextSetBit(0))
        assertEquals(5, bits.nextSetBit(4))
        assertEquals(4, bits.nextUnsetBit(3))
    }

    @Test
    fun emptyAfterTrim() {
        val bits = mutableBitSetOf(300)
        bits.clear(300)
        bits.trim()
        assertTrue(bits.isEmpty())
        assertEquals(0, bits.wordCount)
    }
}
