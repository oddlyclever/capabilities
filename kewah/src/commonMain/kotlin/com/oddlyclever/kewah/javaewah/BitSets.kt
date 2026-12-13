/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah.javaewah

import com.oddlyclever.kewah.BitSet as KewahBitSet
import com.oddlyclever.kewah.MutableBitSet
import com.oddlyclever.kewah.WordArray
import com.oddlyclever.kewah.mutableBitSetOf

// The names of JavaEWAH's `datastructure` package, over kewah's uncompressed bitsets.

/** JavaEWAH's name for [MutableBitSet]. kewah's own `BitSet` is the read-only view. */
public typealias BitSet = MutableBitSet

/** JavaEWAH's name for [com.oddlyclever.kewah.ImmutableBitSet]. */
public typealias ImmutableBitSet = com.oddlyclever.kewah.ImmutableBitSet

/** [MutableBitSet.andAssign]: changes this set. */
public fun MutableBitSet.and(bs: WordArray): Unit = andAssign(bs)

/** [MutableBitSet.orAssign]: changes this set. */
public fun MutableBitSet.or(bs: WordArray): Unit = orAssign(bs)

/** [MutableBitSet.xorAssign]: changes this set. */
public fun MutableBitSet.xor(bs: WordArray): Unit = xorAssign(bs)

/** [MutableBitSet.andNotAssign]: changes this set. */
public fun MutableBitSet.andNot(bs: WordArray): Unit = andNotAssign(bs)

/** [MutableBitSet.clear] of one bit. */
public fun MutableBitSet.unset(i: Int): Unit = clear(i)

/** [MutableBitSet.copy]. */
public fun MutableBitSet.clone(): MutableBitSet = copy()

/** `BitSet.cardinality`. */
public fun KewahBitSet.cardinality(): Int = cardinality

/** `BitSet.sizeInBits`: how many bits its words have room for. */
public fun KewahBitSet.size(): Int = sizeInBits

/** `BitSet.isEmpty`. */
public fun KewahBitSet.empty(): Boolean = isEmpty()

/** `BitSet.iterator`: the set bits, ascending. */
public fun KewahBitSet.intIterator(): IntIterator = iterator()

/** `BitSet.unsetIterator`: the unset bits, ascending. */
public fun KewahBitSet.unsetIntIterator(): IntIterator = unsetIterator()

/** `BitSet.andCardinality`. */
public fun KewahBitSet.andcardinality(bs: WordArray): Int = andCardinality(bs)

/** `BitSet.orCardinality`. */
public fun KewahBitSet.orcardinality(bs: WordArray): Int = orCardinality(bs)

/** `BitSet.xorCardinality`. */
public fun KewahBitSet.xorcardinality(bs: WordArray): Int = xorCardinality(bs)

/** `BitSet.andNotCardinality`. */
public fun KewahBitSet.andNotcardinality(bs: WordArray): Int = andNotCardinality(bs)

/** JavaEWAH's static `bitmapOf`: a bitset with [setBits] set. */
public fun MutableBitSet.Companion.bitmapOf(vararg setBits: Int): MutableBitSet = mutableBitSetOf(*setBits)
