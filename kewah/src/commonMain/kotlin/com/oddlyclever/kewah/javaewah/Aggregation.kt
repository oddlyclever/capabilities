/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah.javaewah

import com.oddlyclever.kewah.EwahBitmap
import com.oddlyclever.kewah.IteratingRlw
import com.oddlyclever.kewah.KewahException
import com.oddlyclever.kewah.cardinality
import com.oddlyclever.kewah.inv
import com.oddlyclever.kewah.iterator
import com.oddlyclever.kewah.toEwahBitmap

/**
 * JavaEWAH's class of static functions over many bitmaps; kewah has them on [EwahBitmap]'s companion.
 *
 * As there, the result is always a new bitmap. JavaEWAH gives back the one it was given when there is only one.
 */
public object FastAggregation {
    /** [EwahBitmap.Companion.or]. */
    public fun or(vararg bitmaps: EwahBitmap): EwahBitmap = EwahBitmap.or(bitmaps.asList())

    /** [EwahBitmap.Companion.or], of what is left in [bitmaps]. */
    public fun or(bitmaps: Iterator<EwahBitmap>): EwahBitmap = EwahBitmap.or(bitmaps.asSequence().toList())

    /** [EwahBitmap.Companion.xor]. */
    public fun xor(vararg bitmaps: EwahBitmap): EwahBitmap = EwahBitmap.xor(bitmaps.asList())

    /** [EwahBitmap.Companion.xor], of what is left in [bitmaps]. */
    public fun xor(bitmaps: Iterator<EwahBitmap>): EwahBitmap = EwahBitmap.xor(bitmaps.asSequence().toList())

    /** [EwahBitmap.Companion.bufferedAnd], with the buffer's size in words first. */
    @Throws(KewahException::class)
    public fun bufferedand(bufSize: Int, vararg bitmaps: EwahBitmap): EwahBitmap = EwahBitmap.bufferedAnd(bitmaps.asList(), bufSize)

    /** [EwahBitmap.Companion.bufferedOr], with the buffer's size in words first. */
    @Throws(KewahException::class)
    public fun bufferedor(bufSize: Int, vararg bitmaps: EwahBitmap): EwahBitmap = EwahBitmap.bufferedOr(bitmaps.asList(), bufSize)

    /** [EwahBitmap.Companion.bufferedXor], with the buffer's size in words first. */
    @Throws(KewahException::class)
    public fun bufferedxor(bufSize: Int, vararg bitmaps: EwahBitmap): EwahBitmap = EwahBitmap.bufferedXor(bitmaps.asList(), bufSize)
}

/** JavaEWAH's class of static functions that combine cursors lazily; kewah has them on [IteratingRlw]'s companion. */
public object IteratorAggregation {
    /** The buffer's size in words where none is given. */
    public const val DEFAULT_MAX_BUF_SIZE: Int = IteratingRlw.DEFAULT_BUFFER_WORDS

    /** The complement of [x], as `IteratingRlw.inv()`. */
    public fun not(x: IteratingRlw): IteratingRlw = x.inv()

    /** [IteratingRlw.Companion.and]. */
    public fun bufferedand(vararg al: IteratingRlw): IteratingRlw = IteratingRlw.and(al.asList())

    /** [IteratingRlw.Companion.and], with the buffer's size in words first. */
    @Throws(KewahException::class)
    public fun bufferedand(bufSize: Int, vararg al: IteratingRlw): IteratingRlw = IteratingRlw.and(al.asList(), bufSize)

    /** [IteratingRlw.Companion.or]. */
    public fun bufferedor(vararg al: IteratingRlw): IteratingRlw = IteratingRlw.or(al.asList())

    /** [IteratingRlw.Companion.or], with the buffer's size in words first. */
    @Throws(KewahException::class)
    public fun bufferedor(bufSize: Int, vararg al: IteratingRlw): IteratingRlw = IteratingRlw.or(al.asList(), bufSize)

    /** [IteratingRlw.Companion.xor]. */
    public fun bufferedxor(vararg al: IteratingRlw): IteratingRlw = IteratingRlw.xor(al.asList())

    /** [IteratingRlw.Companion.xor], with the buffer's size in words first. */
    @Throws(KewahException::class)
    public fun bufferedxor(bufSize: Int, vararg al: IteratingRlw): IteratingRlw = IteratingRlw.xor(al.asList(), bufSize)
}

/** JavaEWAH's class of static functions that read what is left under a cursor; kewah has them on the cursor itself. */
public object IteratorUtil {
    /** The set bits under [i], as iterating it gives them. */
    public fun toSetBitsIntIterator(i: IteratingRlw): IntIterator = i.iterator()

    /** The set bits under [i], as iterating it gives them. */
    public fun toSetBitsIterator(i: IteratingRlw): Iterator<Int> = i.iterator()

    /** What is under [i] as a bitmap, as `IteratingRlw.toEwahBitmap()`. */
    public fun materialize(i: IteratingRlw): EwahBitmap = i.toEwahBitmap()

    /** How many bits are set under [i], as `IteratingRlw.cardinality()`. */
    public fun cardinality(i: IteratingRlw): Int = i.cardinality()

    /** A cursor over each of [x]. */
    public fun toIterators(vararg x: EwahBitmap): Array<IteratingRlw> = Array(x.size) { x[it].iteratingRlw() }
}
