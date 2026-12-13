/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

import kotlin.random.Random
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The word size, as JavaEWAH's tests import it. */
internal const val WORD_IN_BITS: Int = EwahBitmap.WORD_IN_BITS

/**
 * A growing reference bitset with the semantics of `java.util.BitSet`, which JavaEWAH's tests compare against.
 *
 * kewah's [MutableBitSet] is JavaEWAH's own bitset: it does not grow on [MutableBitSet.set], and its `and` leaves words
 * beyond the shorter operand alone. This wrapper grows it first, so the comparisons mean what they did against the JDK.
 */
internal class ReferenceBitSet {
    val bits = MutableBitSet()

    private fun ensure(sizeInBits: Int) {
        if (bits.sizeInBits < sizeInBits) bits.resize(sizeInBits)
    }

    private fun align(other: ReferenceBitSet) {
        val size = maxOf(bits.sizeInBits, other.bits.sizeInBits)
        ensure(size)
        other.ensure(size)
    }

    operator fun get(index: Int): Boolean = index < bits.sizeInBits && bits[index]

    fun set(index: Int) {
        ensure(index + 1)
        bits.set(index)
    }

    fun clear(index: Int) {
        if (index < bits.sizeInBits) bits.clear(index)
    }

    val cardinality: Int get() = bits.cardinality

    fun copy(): ReferenceBitSet = ReferenceBitSet().also { it.or(this) }

    fun or(other: ReferenceBitSet) { align(other); bits.orAssign(other.bits) }
    fun and(other: ReferenceBitSet) { align(other); bits.andAssign(other.bits) }
    fun andNot(other: ReferenceBitSet) { align(other); bits.andNotAssign(other.bits) }
    fun xor(other: ReferenceBitSet) { align(other); bits.xorAssign(other.bits) }

    /** The set bits, ascending, found by scanning: independent of the iterator under test. */
    fun setBits(): List<Int> {
        val out = ArrayList<Int>()
        for (k in 0 until bits.wordCount) {
            var word = bits.word(k)
            while (word != 0L) {
                val lowest = word and -word
                out.add(k * 64 + (lowest - 1).countOneBits())
                word = word xor lowest
            }
        }
        return out
    }
}

/** A compressed bitmap and a reference bitset that every mutation is applied to, checked against each other. */
internal class EwahBitSetPair {
    var bitmap = EwahBitmap()
        private set
    private val bitSet = ReferenceBitSet()

    fun validate() {
        assertEquals(bitSet.cardinality, bitmap.cardinality)
        val forward = bitSet.setBits()
        val fromBitmap = bitmap.toList()
        assertEquals(forward, fromBitmap)
        for (bit in fromBitmap) assertTrue(bitmap[bit])

        val backward = ArrayList<Int>()
        val reverse = bitmap.reverseIterator()
        while (reverse.hasNext()) backward.add(reverse.nextInt())
        assertEquals(forward.asReversed(), backward)

        val result = EwahBitmap() or bitmap
        assertEquals(bitmap, result)
        assertEquals(result, bitmap)
        assertTrue(bitmap.isEmpty() || bitmap.firstSetBit == bitmap.iterator().nextInt())
    }

    fun or(other: EwahBitSetPair) { bitmap = bitmap or other.bitmap; bitSet.or(other.bitSet) }
    fun and(other: EwahBitSetPair) { bitmap = bitmap and other.bitmap; bitSet.and(other.bitSet) }
    fun andNot(other: EwahBitSetPair) { bitmap = bitmap andNot other.bitmap; bitSet.andNot(other.bitSet) }
    fun xor(other: EwahBitSetPair) { bitmap = bitmap xor other.bitmap; bitSet.xor(other.bitSet) }
    fun set(value: Int) { bitSet.set(value); bitmap.set(value) }
    fun clear(value: Int) { bitSet.clear(value); bitmap.clear(value) }
}

/**
 * The set bits an [IteratingRlw] walks over, from its current run-length word to the end, as JavaEWAH's
 * `IntIteratorOverIteratingRLW` reads them: each word's run, then its literal words.
 */
internal fun setBitsOf(rlw: IteratingRlw): List<Int> {
    val out = ArrayList<Int>()
    var position = 0
    do {
        val run = (rlw.runningLength * WORD_IN_BITS).toInt()
        if (rlw.runningBit) for (i in 0 until run) out.add(position + i)
        position += run
        for (w in 0 until rlw.numberOfLiteralWords) {
            var word = rlw.literalWordAt(w)
            while (word != 0L) {
                val lowest = word and -word
                out.add(position + (lowest - 1).countOneBits())
                word = word xor lowest
            }
            position += WORD_IN_BITS
        }
    } while (rlw.next())
    return out
}

/** Every element an [IntIterator] still has, in order. */
internal fun IntIterator.drain(): List<Int> {
    val out = ArrayList<Int>()
    while (hasNext()) out.add(nextInt())
    return out
}

/** The bits of [reference], compared with [bitmap] through every reading path: get, iteration, cardinality. */
internal fun assertSameBits(reference: ReferenceBitSet, bitmap: EwahBitmap) {
    val expected = reference.setBits()
    assertEquals(expected, bitmap.toList(), "iteration")
    assertEquals(expected.size, bitmap.cardinality, "cardinality")
    assertEquals(expected, bitmap.toIntArray().toList(), "toIntArray")
    for (bit in expected) assertTrue(bitmap[bit], "get($bit)")
}

/** A reference bitset holding exactly [bits]. */
internal fun referenceOf(bits: Iterable<Int>): ReferenceBitSet = ReferenceBitSet().apply { bits.forEach { set(it) } }

/** A shuffled copy, as `Collections.shuffle` made, but from a fixed seed. */
internal fun <T> List<T>.shuffledWith(random: Random): List<T> = shuffled(random)

/** Asserts that [block] fails with kewah's exception, and returns it. */
internal inline fun assertKewahFailure(block: () -> Unit): KewahException {
    try {
        block()
    } catch (e: KewahException) {
        return e
    }
    throw AssertionError("Expected KewahException")
}

/** Asserts [bitmap] holds no set bit in `[from, to)`. */
internal fun assertNoneSet(bitmap: EwahBitmap, from: Int, to: Int) {
    for (i in from until to) assertFalse(bitmap[i], "bit $i")
}
