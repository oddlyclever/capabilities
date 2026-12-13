/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

/** Where the result of a logical operation is written, word by word: a bitmap, or something that only counts. */
internal interface BitmapStorage {
    fun addWord(newData: Long)

    fun addLiteralWord(newData: Long)

    fun addStreamOfLiteralWords(buffer: Buffer, start: Int, number: Int)

    fun addStreamOfEmptyWords(v: Boolean, number: Long)

    fun addStreamOfNegatedLiteralWords(buffer: Buffer, start: Int, number: Int)

    fun clear()

    fun setSizeInBitsWithinLastWord(size: Int)
}

/** A [BitmapStorage] that only counts the set bits written to it. */
internal class BitCounter : BitmapStorage {
    /** The number of set bits written so far. */
    var count: Int = 0
        private set

    override fun addWord(newData: Long) {
        count += newData.countOneBits()
    }

    override fun addLiteralWord(newData: Long) {
        count += newData.countOneBits()
    }

    override fun addStreamOfLiteralWords(buffer: Buffer, start: Int, number: Int) {
        for (i in start until start + number) addLiteralWord(buffer.getWord(i))
    }

    override fun addStreamOfEmptyWords(v: Boolean, number: Long) {
        if (v) count += (number * WORD_BITS).toInt()
    }

    override fun addStreamOfNegatedLiteralWords(buffer: Buffer, start: Int, number: Int) {
        for (i in start until start + number) addLiteralWord(buffer.getWord(i).inv())
    }

    override fun clear() {
        count = 0
    }

    override fun setSizeInBitsWithinLastWord(size: Int) {
        // Counting ignores the size in bits.
    }
}

/**
 * A [BitmapStorage] that fails with [NonEmptyException] the moment a set bit is written to it: the cheap way to ask
 * whether an operation's result is empty without building it.
 */
internal class NonEmptyVirtualStorage : BitmapStorage {
    override fun addWord(newData: Long) {
        if (newData != 0L) throw NonEmptyException.INSTANCE
    }

    override fun addLiteralWord(newData: Long) {
        if (newData != 0L) throw NonEmptyException.INSTANCE
    }

    override fun addStreamOfLiteralWords(buffer: Buffer, start: Int, number: Int) {
        for (x in start until start + number) {
            if (buffer.getWord(x) != 0L) throw NonEmptyException.INSTANCE
        }
    }

    override fun addStreamOfEmptyWords(v: Boolean, number: Long) {
        if (v && number > 0) throw NonEmptyException.INSTANCE
    }

    override fun addStreamOfNegatedLiteralWords(buffer: Buffer, start: Int, number: Int) {
        if (number > 0) throw NonEmptyException.INSTANCE
    }

    override fun clear() {
        // Nothing is kept.
    }

    override fun setSizeInBitsWithinLastWord(size: Int) {
        // Nothing is kept.
    }

    /** Thrown to stop an operation as soon as its result is known to be non-empty. One instance, reused. */
    class NonEmptyException private constructor() : RuntimeException() {
        companion object {
            val INSTANCE: NonEmptyException = NonEmptyException()
        }
    }
}
