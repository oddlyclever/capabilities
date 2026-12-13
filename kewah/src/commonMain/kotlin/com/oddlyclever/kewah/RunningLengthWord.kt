/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

/**
 * A running-length word, read and written in place in a [Buffer].
 *
 * Its layout, from the lowest bit: the running bit; 32 bits of running length, the number of empty words of that bit;
 * then 31 bits counting the literal words that follow it.
 */
internal class RunningLengthWord(
    val buffer: Buffer,
    var position: Int,
) {
    val numberOfLiteralWords: Int get() = getNumberOfLiteralWords(buffer, position)

    val runningBit: Boolean get() = getRunningBit(buffer, position)

    val runningLength: Long get() = getRunningLength(buffer, position)

    fun setNumberOfLiteralWords(number: Long) {
        setNumberOfLiteralWords(buffer, position, number)
    }

    fun setRunningBit(b: Boolean) {
        setRunningBit(buffer, position, b)
    }

    fun setRunningLength(number: Long) {
        setRunningLength(buffer, position, number)
    }

    /** The number of uncompressed words this running-length word stands for. */
    fun size(): Long = runningLength + numberOfLiteralWords

    fun copy(): RunningLengthWord = RunningLengthWord(buffer, position)

    override fun toString(): String =
        "running bit = $runningBit running length = $runningLength number of lit. words $numberOfLiteralWords"

    companion object {
        /** The number of bits holding the running length of empty words. */
        const val RUNNING_LENGTH_BITS: Int = 32

        private const val LITERAL_BITS: Int = 64 - 1 - RUNNING_LENGTH_BITS

        /** The largest number of literal words after one running-length word. */
        const val LARGEST_LITERAL_COUNT: Int = (1 shl LITERAL_BITS) - 1

        /** The largest number of empty words in one run. */
        const val LARGEST_RUNNING_LENGTH_COUNT: Long = (1L shl RUNNING_LENGTH_BITS) - 1

        private const val RUNNING_LENGTH_PLUS_RUNNING_BIT: Long = (1L shl (RUNNING_LENGTH_BITS + 1)) - 1
        private const val SHIFTED_LARGEST_RUNNING_LENGTH_COUNT: Long = LARGEST_RUNNING_LENGTH_COUNT shl 1
        private const val NOT_RUNNING_LENGTH_PLUS_RUNNING_BIT: Long = RUNNING_LENGTH_PLUS_RUNNING_BIT.inv()
        private const val NOT_SHIFTED_LARGEST_RUNNING_LENGTH_COUNT: Long = SHIFTED_LARGEST_RUNNING_LENGTH_COUNT.inv()

        fun getNumberOfLiteralWords(buffer: Buffer, position: Int): Int =
            (buffer.getWord(position) ushr (1 + RUNNING_LENGTH_BITS)).toInt()

        fun getRunningBit(buffer: Buffer, position: Int): Boolean = (buffer.getWord(position) and 1L) != 0L

        fun getRunningLength(buffer: Buffer, position: Int): Long =
            (buffer.getWord(position) ushr 1) and LARGEST_RUNNING_LENGTH_COUNT

        fun setNumberOfLiteralWords(buffer: Buffer, position: Int, number: Long) {
            buffer.orWord(position, NOT_RUNNING_LENGTH_PLUS_RUNNING_BIT)
            buffer.andWord(position, (number shl (RUNNING_LENGTH_BITS + 1)) or RUNNING_LENGTH_PLUS_RUNNING_BIT)
        }

        fun setRunningBit(buffer: Buffer, position: Int, b: Boolean) {
            if (b) buffer.orWord(position, 1L) else buffer.andWord(position, 1L.inv())
        }

        fun setRunningLength(buffer: Buffer, position: Int, number: Long) {
            buffer.orWord(position, SHIFTED_LARGEST_RUNNING_LENGTH_COUNT)
            buffer.andWord(position, (number shl 1) or NOT_SHIFTED_LARGEST_RUNNING_LENGTH_COUNT)
        }
    }
}

/**
 * A running-length word copied out of its buffer, so it can be changed and read without touching the buffer.
 */
internal class BufferedRunningLengthWord(a: Long) {
    /** How many of this word's literal words have been consumed so far. */
    var literalWordOffset: Int = 0
    var numberOfLiteralWords: Int = 0
    var runningBit: Boolean = false
    var runningLength: Long = 0

    init {
        reset(a)
        literalWordOffset = 0
    }

    constructor(rlw: RunningLengthWord) : this(rlw.buffer.getWord(rlw.position))

    fun discardFirstWords(count: Long) {
        var x = count
        if (runningLength >= x) {
            runningLength -= x
            return
        }
        x -= runningLength
        runningLength = 0
        literalWordOffset += x.toInt()
        numberOfLiteralWords -= x.toInt()
    }

    fun reset(a: Long) {
        numberOfLiteralWords = (a ushr (1 + RunningLengthWord.RUNNING_LENGTH_BITS)).toInt()
        runningBit = (a and 1L) != 0L
        runningLength = ((a ushr 1) and RunningLengthWord.LARGEST_RUNNING_LENGTH_COUNT).toInt().toLong()
        literalWordOffset = 0
    }

    fun reset(rlw: RunningLengthWord) {
        reset(rlw.buffer.getWord(rlw.position))
    }

    /** The number of uncompressed words this word stands for. */
    fun size(): Long = runningLength + numberOfLiteralWords

    fun copy(): BufferedRunningLengthWord {
        val answer = BufferedRunningLengthWord(0L)
        answer.literalWordOffset = literalWordOffset
        answer.numberOfLiteralWords = numberOfLiteralWords
        answer.runningBit = runningBit
        answer.runningLength = runningLength
        return answer
    }

    override fun toString(): String =
        "running bit = $runningBit running length = $runningLength number of lit. words $numberOfLiteralWords"
}
