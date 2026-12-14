/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

/** Helpers over [IteratingRlw] cursors. */
internal object IteratorUtil {
    /** The set bits under [i], ascending. Consumes [i]. */
    fun toSetBitsIntIterator(i: IteratingRlw): IntIterator = IteratingRlwSetBitIterator(i)

    /** Writes everything under [i] into [c]. Consumes [i]. */
    fun materialize(i: IteratingRlw, c: BitmapStorage) {
        while (true) {
            if (i.runningLength > 0) c.addStreamOfEmptyWords(i.runningBit, i.runningLength)
            val il = i.numberOfLiteralWords
            for (k in 0 until il) c.addWord(i.literalWordAt(k))
            if (!i.next()) break
        }
    }

    /** The number of set bits under [i]. Consumes [i]. */
    fun cardinality(i: IteratingRlw): Int {
        var answer = 0
        while (true) {
            if (i.runningBit) answer += (i.runningLength * WORD_BITS).toInt()
            val lw = i.numberOfLiteralWords
            for (k in 0 until lw) answer += i.literalWordAt(k).countOneBits()
            if (!i.next()) break
        }
        return answer
    }

    /** A cursor over each of [x]. */
    fun toIterators(vararg x: EwahBitmap): Array<IteratingRlw> =
        Array(x.size) { IteratingBufferedRunningLengthWord(x[it]) }

    /** Writes at most [max] words from [i] into [c], returning how many it wrote. */
    fun materialize(i: IteratingRlw, c: BitmapStorage, max: Long): Long {
        val origMax = max
        var left = max
        while (true) {
            if (i.runningLength > 0) {
                var l = i.runningLength
                if (l > left) l = left
                c.addStreamOfEmptyWords(i.runningBit, l)
                left -= l
            }
            val l = i.numberOfLiteralWords.toLong()
            for (k in 0 until l.toInt()) c.addWord(i.literalWordAt(k))
            if (left > 0) {
                if (!i.next()) break
            } else {
                break
            }
        }
        return origMax - left
    }

    /** A new bitmap holding everything under [i]. Consumes [i]. */
    fun materialize(i: IteratingRlw): EwahBitmap {
        val ewah = EwahBitmap()
        materialize(i, ewah.storage)
        return ewah
    }
}

/**
 * A new bitmap holding the words that remain under this cursor, consuming them. Its [EwahBitmap.sizeInBits] is a whole
 * number of words, since a cursor does not know where its last word's bits end.
 */
public fun IteratingRlw.toEwahBitmap(): EwahBitmap = IteratorUtil.materialize(this)

/** The number of set bits that remain under this cursor, consuming them. */
public fun IteratingRlw.cardinality(): Int = IteratorUtil.cardinality(this)

/**
 * The set bits that remain under this cursor, ascending, so that `for (bit in cursor)` reads them. Reading them
 * consumes the cursor, as reading an `Iterator` does; [IteratingRlw.copy] first to keep it.
 */
public operator fun IteratingRlw.iterator(): IntIterator = IteratorUtil.toSetBitsIntIterator(this)

/** A cursor over the complement of this one's words, word by word, which reads by reading this one. */
public fun IteratingRlw.inv(): IteratingRlw = IteratorAggregation.not(this)
