/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

/** A read-only sequence of 64-bit words, bit `i` of the whole being bit `i % 64` of word `i / 64`. */
public interface WordArray {
    /** The number of words. */
    public val wordCount: Int

    /** The word at [index], from `0 until wordCount`. */
    public fun word(index: Int): Long
}

/**
 * An uncompressed bitset, read-only, as [List] is to [MutableList].
 *
 * Its size is a whole number of words; bits beyond it read as unset. Operations taking another [WordArray] treat the
 * shorter one as padded with unset bits.
 */
public interface BitSet : WordArray, Iterable<Int> {
    /** Whether bit [index] is set. A bit outside the set's words is not. */
    public operator fun get(index: Int): Boolean {
        if (index < 0) return false
        val x = index / WORD_BITS
        return x < wordCount && (word(x) and (1L shl index)) != 0L
    }

    /** Whether bit [index] is set, so that `index in bitSet` reads naturally. */
    public operator fun contains(index: Int): Boolean = get(index)

    /** The number of set bits. */
    public val cardinality: Int
        get() {
            var sum = 0
            for (k in 0 until wordCount) sum += word(k).countOneBits()
            return sum
        }

    /** The number of bits the set holds: its word count times 64. */
    public val sizeInBits: Int get() = wordCount * WORD_BITS

    /** Whether no bit is set. */
    public fun isEmpty(): Boolean {
        for (k in 0 until wordCount) if (word(k) != 0L) return false
        return true
    }

    /** The set bits in ascending order. [IntIterator.nextInt] does not box. */
    override fun iterator(): IntIterator = PositionIterator(nextSetBit(0)) { nextSetBit(it) }

    /** The unset bits within [sizeInBits], in ascending order. */
    public fun unsetIterator(): IntIterator = PositionIterator(nextUnsetBit(0)) { nextUnsetBit(it) }

    /** The lowest set bit at or after [from], or `-1` when there is none. */
    public fun nextSetBit(from: Int): Int {
        var x = from / WORD_BITS
        if (x >= wordCount) return -1
        val w = word(x) ushr from
        if (w != 0L) return from + w.countTrailingZeroBits()
        ++x
        while (x < wordCount) {
            val word = word(x)
            if (word != 0L) return x * WORD_BITS + word.countTrailingZeroBits()
            ++x
        }
        return -1
    }

    /** The lowest unset bit at or after [from] and within [sizeInBits], or `-1` when there is none. */
    public fun nextUnsetBit(from: Int): Int {
        var x = from / WORD_BITS
        if (x >= wordCount) return -1
        val w = word(x).inv() ushr from
        if (w != 0L) return from + w.countTrailingZeroBits()
        ++x
        while (x < wordCount) {
            val word = word(x)
            if (word != 0L.inv()) return x * WORD_BITS + word.inv().countTrailingZeroBits()
            ++x
        }
        return -1
    }

    /** Whether this set and [other] share a set bit. */
    public fun intersects(other: WordArray): Boolean {
        for (k in 0 until minOf(wordCount, other.wordCount)) {
            if ((word(k) and other.word(k)) != 0L) return true
        }
        return false
    }

    /** The number of bits set in both. */
    public fun andCardinality(other: WordArray): Int {
        var sum = 0
        for (k in 0 until minOf(wordCount, other.wordCount)) sum += (word(k) and other.word(k)).countOneBits()
        return sum
    }

    /** The number of bits set in either. */
    public fun orCardinality(other: WordArray): Int {
        var sum = 0
        val common = minOf(wordCount, other.wordCount)
        for (k in 0 until common) sum += (word(k) or other.word(k)).countOneBits()
        return sum + tailCardinality(this, other, common)
    }

    /** The number of bits set in exactly one. */
    public fun xorCardinality(other: WordArray): Int {
        var sum = 0
        val common = minOf(wordCount, other.wordCount)
        for (k in 0 until common) sum += (word(k) xor other.word(k)).countOneBits()
        return sum + tailCardinality(this, other, common)
    }

    /** The number of bits set in this set and not in [other]. */
    public fun andNotCardinality(other: WordArray): Int {
        var sum = 0
        for (k in 0 until minOf(wordCount, other.wordCount)) sum += (word(k) and other.word(k).inv()).countOneBits()
        return sum
    }

    /** A new [MutableBitSet] with the same bits. */
    public fun toMutableBitSet(): MutableBitSet = MutableBitSet.ofWords(LongArray(wordCount) { word(it) })
}

/**
 * An uncompressed bitset that can be changed: bits set, cleared and flipped singly or in ranges, and combined in place
 * with another set by [andAssign], [orAssign], [xorAssign] and [andNotAssign].
 *
 * It holds `(sizeInBits + 63) / 64` words. Changing a bit beyond them fails; [resize] grows it, and [orAssign] and
 * [xorAssign] grow it to the other set's size.
 */
public class MutableBitSet(sizeInBits: Int = 0) : BitSet {
    private var data: LongArray = LongArray((sizeInBits + WORD_BITS - 1) / WORD_BITS)

    override val wordCount: Int get() = data.size

    override fun word(index: Int): Long = data[index]

    /**
     * Sets bit [index] to [value].
     *
     * @throws KewahException when [index] is outside the set's words.
     */
    @Throws(KewahException::class)
    public operator fun set(index: Int, value: Boolean) {
        if (value) set(index) else clear(index)
    }

    /**
     * Sets bit [index].
     *
     * @throws KewahException when [index] is outside the set's words.
     */
    @Throws(KewahException::class)
    public fun set(index: Int) {
        checkIndex(index)
        data[index / WORD_BITS] = data[index / WORD_BITS] or (1L shl index)
    }

    /**
     * Sets the bits from [start] inclusive to [end] exclusive.
     *
     * @throws KewahException when the range is outside the set's words.
     */
    @Throws(KewahException::class)
    public fun set(start: Int, end: Int) {
        if (start == end) return
        checkRange(start, end)
        val firstWord = start / WORD_BITS
        val endWord = (end - 1) / WORD_BITS
        if (firstWord == endWord) {
            data[firstWord] = data[firstWord] or ((ALL_ONES shl start) and (ALL_ONES ushr -end))
            return
        }
        data[firstWord] = data[firstWord] or (ALL_ONES shl start)
        for (i in firstWord + 1 until endWord) data[i] = ALL_ONES
        data[endWord] = data[endWord] or (ALL_ONES ushr -end)
    }

    /**
     * Sets the bits from [start] inclusive to [end] exclusive to [value].
     *
     * @throws KewahException when the range is outside the set's words.
     */
    @Throws(KewahException::class)
    public fun set(start: Int, end: Int, value: Boolean) {
        if (value) set(start, end) else clear(start, end)
    }

    /** Clears every bit, keeping the size. */
    public fun clear() {
        data.fill(0L)
    }

    /**
     * Clears bit [index].
     *
     * @throws KewahException when [index] is outside the set's words.
     */
    @Throws(KewahException::class)
    public fun clear(index: Int) {
        checkIndex(index)
        data[index / WORD_BITS] = data[index / WORD_BITS] and (1L shl index).inv()
    }

    /**
     * Clears the bits from [start] inclusive to [end] exclusive.
     *
     * @throws KewahException when the range is outside the set's words.
     */
    @Throws(KewahException::class)
    public fun clear(start: Int, end: Int) {
        if (start == end) return
        checkRange(start, end)
        val firstWord = start / WORD_BITS
        val endWord = (end - 1) / WORD_BITS
        if (firstWord == endWord) {
            data[firstWord] = data[firstWord] and ((ALL_ONES shl start) and (ALL_ONES ushr -end)).inv()
            return
        }
        data[firstWord] = data[firstWord] and (ALL_ONES shl start).inv()
        for (i in firstWord + 1 until endWord) data[i] = 0L
        data[endWord] = data[endWord] and (ALL_ONES ushr -end).inv()
    }

    /**
     * Flips bit [index].
     *
     * @throws KewahException when [index] is outside the set's words.
     */
    @Throws(KewahException::class)
    public fun flip(index: Int) {
        checkIndex(index)
        data[index / WORD_BITS] = data[index / WORD_BITS] xor (1L shl index)
    }

    /**
     * Flips the bits from [start] inclusive to [end] exclusive.
     *
     * @throws KewahException when the range is outside the set's words.
     */
    @Throws(KewahException::class)
    public fun flip(start: Int, end: Int) {
        if (start == end) return
        checkRange(start, end)
        val firstWord = start / WORD_BITS
        val endWord = (end - 1) / WORD_BITS
        data[firstWord] = data[firstWord] xor (ALL_ONES shl start).inv()
        for (i in firstWord until endWord) data[i] = data[i].inv()
        data[endWord] = data[endWord] xor (ALL_ONES ushr -end)
    }

    /** Keeps only the bits also set in [other], in place. */
    public fun andAssign(other: WordArray) {
        val common = minOf(wordCount, other.wordCount)
        for (k in 0 until common) data[k] = data[k] and other.word(k)
        // Beyond the other set's words its bits are unset, so nothing there survives. JavaEWAH leaves these words
        // unchanged, which keeps bits the other set does not have.
        for (k in common until wordCount) data[k] = 0L
    }

    /** Adds the bits set in [other], in place, growing to its size if it is larger. */
    public fun orAssign(other: WordArray) {
        if (wordCount < other.wordCount) resize(other.wordCount * WORD_BITS)
        for (k in 0 until other.wordCount) data[k] = data[k] or other.word(k)
    }

    /** Flips the bits set in [other], in place, growing to its size if it is larger. */
    public fun xorAssign(other: WordArray) {
        if (wordCount < other.wordCount) resize(other.wordCount * WORD_BITS)
        for (k in 0 until other.wordCount) data[k] = data[k] xor other.word(k)
    }

    /** Clears the bits set in [other], in place. */
    public fun andNotAssign(other: WordArray) {
        for (k in 0 until minOf(wordCount, other.wordCount)) data[k] = data[k] and other.word(k).inv()
    }

    /** Changes the size to hold [sizeInBits] bits, rounded up to whole words, keeping the bits that still fit. */
    public fun resize(sizeInBits: Int) {
        data = data.copyOf((sizeInBits + WORD_BITS - 1) / WORD_BITS)
    }

    /** Drops the trailing words that have no set bit. */
    public fun trim() {
        for (k in wordCount - 1 downTo 0) {
            if (data[k] != 0L) {
                if (k + 1 < wordCount) data = data.copyOf(k + 1)
                return
            }
        }
        data = LongArray(0)
    }

    /**
     * Removes the word at [index], moving the later words down by one; every bit above it moves 64 positions lower.
     *
     * @throws KewahException when [index] is outside `0 until wordCount`.
     */
    @Throws(KewahException::class)
    public fun removeWord(index: Int) {
        if (index < 0 || index >= wordCount) {
            throw KewahException("Word $index is outside 0 until $wordCount")
        }
        val newData = LongArray(data.size - 1)
        data.copyInto(newData, 0, 0, index)
        data.copyInto(newData, index, index + 1, data.size)
        data = newData
    }

    /** An independent copy. */
    public fun copy(): MutableBitSet = ofWords(data.copyOf())

    override fun toMutableBitSet(): MutableBitSet = copy()

    /** Equal to any [BitSet] with the same set bits, whatever their sizes. */
    override fun equals(other: Any?): Boolean = other is BitSet && sameBits(this, other)

    override fun hashCode(): Int = bitsHashCode(this)

    /** The set bits, as `{1,5,9}`. */
    override fun toString(): String = bitsToString(this)

    private fun checkIndex(index: Int) {
        if (index < 0 || index / WORD_BITS >= data.size) {
            throw KewahException("Bit $index is outside 0 until ${data.size * WORD_BITS}")
        }
    }

    private fun checkRange(start: Int, end: Int) {
        if (start < 0 || end < start || (end - 1) / WORD_BITS >= data.size) {
            throw KewahException("Range $start until $end is outside 0 until ${data.size * WORD_BITS}")
        }
    }

    /** Public so that functions can be added to it, as the JavaEWAH-name layer does. */
    public companion object {
        private const val ALL_ONES: Long = -1L

        /** A set over exactly [words], which it takes ownership of. */
        internal fun ofWords(words: LongArray): MutableBitSet = MutableBitSet().also { it.data = words }
    }
}

/**
 * An uncompressed bitset that never changes, over a copy of [words].
 *
 * Bit `i` is bit `i % 64` of `words[i / 64]`.
 */
public class ImmutableBitSet(words: LongArray) : BitSet {
    private val data: LongArray = words.copyOf()

    override val wordCount: Int get() = data.size

    override fun word(index: Int): Long = data[index]

    /** Equal to any [BitSet] with the same set bits, whatever their sizes. */
    override fun equals(other: Any?): Boolean = other is BitSet && sameBits(this, other)

    override fun hashCode(): Int = bitsHashCode(this)

    /** The set bits, as `{1,5,9}`. */
    override fun toString(): String = bitsToString(this)
}

/**
 * A [MutableBitSet] just large enough for [bits], with them set, as `mutableListOf` builds a list.
 *
 * @throws KewahException when a bit is negative.
 */
@Throws(KewahException::class)
public fun mutableBitSetOf(vararg bits: Int): MutableBitSet {
    var maxv = 0
    for (k in bits) if (maxv < k) maxv = k
    val a = MutableBitSet(maxv + 1)
    for (k in bits) a.set(k)
    return a
}

/** Steps through positions: [first], then each `next(previous + 1)` until it returns `-1`. */
private class PositionIterator(first: Int, private val next: (Int) -> Int) : IntIterator() {
    private var i = first

    override fun hasNext(): Boolean = i >= 0

    override fun nextInt(): Int {
        if (i < 0) throw NoSuchElementException()
        val j = i
        i = next(i + 1)
        return j
    }
}

/** The bits set in whichever of [a] and [b] is longer, from word [from] on. */
private fun tailCardinality(a: WordArray, b: WordArray, from: Int): Int {
    val longer = if (b.wordCount < a.wordCount) a else b
    var sum = 0
    for (k in from until longer.wordCount) sum += longer.word(k).countOneBits()
    return sum
}

/** Whether [a] and [b] have the same set bits, the shorter padded with unset bits. */
internal fun sameBits(a: WordArray, b: WordArray): Boolean {
    val common = minOf(a.wordCount, b.wordCount)
    for (k in 0 until common) if (a.word(k) != b.word(k)) return false
    val longer = if (b.wordCount < a.wordCount) a else b
    for (k in common until longer.wordCount) if (longer.word(k) != 0L) return false
    return true
}

/**
 * JavaEWAH's bitset hash, taken over the words up to the last non-zero one, so that sets [sameBits] calls equal hash
 * equally whatever their trailing unset words.
 */
internal fun bitsHashCode(a: WordArray): Int {
    var last = a.wordCount - 1
    while (last >= 0 && a.word(last) == 0L) last--
    var hash = 0L
    for (k in 0..last) hash = hash * 31 + a.word(k)
    return hash.toInt()
}

/** The set bits of [a], as `{1,5,9}`. */
internal fun bitsToString(a: BitSet): String {
    val answer = StringBuilder("{")
    val i = a.iterator()
    if (i.hasNext()) answer.append(i.nextInt())
    while (i.hasNext()) {
        answer.append(",")
        answer.append(i.nextInt())
    }
    answer.append("}")
    return answer.toString()
}
