/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah.javaewah

import com.oddlyclever.kewah.EwahBitmap
import com.oddlyclever.kewah.IteratingRlw
import com.oddlyclever.kewah.KewahException

// JavaEWAH's names over kewah's API, for code ported from Java: change the imports, and it compiles. Nothing outside this
// package depends on it, and new code has no use for it.
//
// Only what Kotlin spells differently is here. What kewah calls by the same name, such as `and`, `or`, `get`, `set`,
// `trim` and `toList`, is already there on the class.

/** JavaEWAH's name for [EwahBitmap]. Its static functions are called on it as in Java: `EWAHCompressedBitmap.or(a, b)`. */
public typealias EWAHCompressedBitmap = EwahBitmap

/** JavaEWAH's name for Kotlin's own iterator of `Int`s. */
public typealias IntIterator = kotlin.collections.IntIterator

/** JavaEWAH's name for [com.oddlyclever.kewah.ChunkIterator]. */
public typealias ChunkIterator = com.oddlyclever.kewah.ChunkIterator

/** JavaEWAH's name for [IteratingRlw]. */
public typealias IteratingRLW = IteratingRlw

// ---------------------------------------------------------------------------------------------------------------------
// EWAHCompressedBitmap

/** [EwahBitmap.sizeInBits]. */
public fun EwahBitmap.sizeInBits(): Int = sizeInBits

/** [EwahBitmap.sizeInBytes]. */
public fun EwahBitmap.sizeInBytes(): Int = sizeInBytes

/** [EwahBitmap.serializedSizeInBytes]. */
public fun EwahBitmap.serializedSizeInBytes(): Int = serializedSizeInBytes

/** [EwahBitmap.cardinality]. */
public fun EwahBitmap.cardinality(): Int = cardinality

/** [EwahBitmap.firstSetBit]: -1 when the bitmap is empty. */
public fun EwahBitmap.getFirstSetBit(): Int = firstSetBit

/** [EwahBitmap.iterator]: the set bits, ascending. */
public fun EwahBitmap.intIterator(): IntIterator = iterator()

/** [EwahBitmap.reverseIterator]: the set bits, descending. */
public fun EwahBitmap.reverseIntIterator(): IntIterator = reverseIterator()

/** [EwahBitmap.unsetIterator]: the unset bits below the size in bits, ascending. */
public fun EwahBitmap.clearIntIterator(): IntIterator = unsetIterator()

/** [EwahBitmap.iteratingRlw]. */
public fun EwahBitmap.getIteratingRLW(): IteratingRLW = iteratingRlw()

/** [EwahBitmap.toList]. */
public fun EwahBitmap.getPositions(): List<Int> = toList()

/** [EwahBitmap.toIntArray]. */
public fun EwahBitmap.toArray(): IntArray = toIntArray()

/** [EwahBitmap.copy]. */
public fun EwahBitmap.clone(): EwahBitmap = copy()

/** [EwahBitmap.addWord]. */
public fun EwahBitmap.add(newData: Long, bitsThatMatter: Int = EwahBitmap.WORD_IN_BITS): Unit = addWord(newData, bitsThatMatter)

/** [EwahBitmap.addEmptyWords]. */
public fun EwahBitmap.addStreamOfEmptyWords(v: Boolean, number: Long): Unit = addEmptyWords(v, number)

/** [EwahBitmap.addEmptyWords], for the `int` that Java widens to a `long` by itself. */
public fun EwahBitmap.addStreamOfEmptyWords(v: Boolean, number: Int): Unit = addEmptyWords(v, number.toLong())

/** Complements this bitmap in place, as in JavaEWAH. kewah's own [EwahBitmap.inv] gives a new one and leaves this alone. */
public fun EwahBitmap.not(): Unit = exchangeWith(inv())

/** Exchanges the contents of this bitmap and [other]. */
public fun EwahBitmap.swap(other: EwahBitmap): Unit = exchangeWith(other)

/** [EwahBitmap.shl]: a new bitmap with every set bit moved up by [b]. */
public fun EwahBitmap.shift(b: Int): EwahBitmap = this shl b

/**
 * Writes this bitmap into [out] from [offset], and returns how many bytes that took. [EwahBitmap.serialize] with nothing
 * gives a new array.
 *
 * JavaEWAH writes the same bytes to a `java.io.DataOutput`, which only the JVM has.
 *
 * @throws KewahException when they do not fit.
 */
@Throws(KewahException::class)
public fun EwahBitmap.serialize(out: ByteArray, offset: Int = 0): Int = serializeInto(out, offset)

/**
 * Replaces this bitmap's contents with those read from [source] at [offset], and returns how many bytes they took, which
 * says where the next one begins.
 *
 * JavaEWAH reads the same bytes from a `java.io.DataInput`, which only the JVM has, and which keeps its own place. It
 * also takes malformed bytes as they come; this refuses them, and then leaves the bitmap as it was.
 *
 * @throws KewahException when the input is truncated or malformed, as [EwahBitmap.Companion.deserialize] says.
 */
@Throws(KewahException::class)
public fun EwahBitmap.deserialize(source: ByteArray, offset: Int = 0): Int {
    val read = EwahBitmap.deserialize(source, offset)
    exchangeWith(read.bitmap)
    return read.bytesRead
}

/** JavaEWAH's static `bitmapOf`: a bitmap with [setBits] set, in any order. */
@Throws(KewahException::class)
public fun EwahBitmap.Companion.bitmapOf(vararg setBits: Int): EwahBitmap = com.oddlyclever.kewah.ewahBitmapOf(*setBits)

// ---------------------------------------------------------------------------------------------------------------------
// IteratingRLW

/** [IteratingRlw.literalWordAt]. */
public fun IteratingRlw.getLiteralWordAt(index: Int): Long = literalWordAt(index)

/** [IteratingRlw.numberOfLiteralWords]. */
public fun IteratingRlw.getNumberOfLiteralWords(): Int = numberOfLiteralWords

/** [IteratingRlw.runningBit]. */
public fun IteratingRlw.getRunningBit(): Boolean = runningBit

/** [IteratingRlw.runningLength]. */
public fun IteratingRlw.getRunningLength(): Long = runningLength

/** [IteratingRlw.size]. */
public fun IteratingRlw.size(): Long = size

/** [IteratingRlw.copy]. */
public fun IteratingRlw.clone(): IteratingRlw = copy()
