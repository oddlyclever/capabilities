/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

/**
 * Walks a bitmap as runs of equal bits ("chunks"): each chunk is a bit value and how many times it repeats.
 *
 * Read the current chunk with [nextBit] and [nextLength], then [move] past all or part of it.
 */
public interface ChunkIterator {
    /** Whether a chunk remains. */
    public fun hasNext(): Boolean

    /** The value of the bits in the current chunk. */
    public fun nextBit(): Boolean

    /** The number of bits left in the current chunk. */
    public fun nextLength(): Int

    /** Moves past the whole of the current chunk. */
    public fun move()

    /** Moves [bits] bits forward, which may take it past the current chunk. */
    public fun move(bits: Int)
}

/** The [ChunkIterator] over a bitmap's words. */
internal class ChunkIteratorImpl(
    private val ewahIter: EwahIterator,
    private val sizeInBits: Int,
) : ChunkIterator {
    private val buffer: Buffer = ewahIter.buffer()
    private var position = 0
    private var runningBit = false
    private var runningLength = 0
    private var word = 0L
    private var wordMask = 0L
    private var wordPosition = 0
    private var wordLength = 0
    private var nextBitValue: Boolean? = null
    private var nextLengthValue = 0
    private var hasNextValue: Boolean = moveToNextRlw()

    override fun hasNext(): Boolean = hasNextValue

    override fun nextBit(): Boolean = nextBitValue!!

    override fun nextLength(): Int = nextLengthValue

    override fun move() {
        move(nextLengthValue)
    }

    override fun move(bits: Int) {
        nextLengthValue -= bits
        if (nextLengthValue <= 0) {
            do {
                nextBitValue = null
                updateNext()
                hasNextValue = moveToNextRlw()
            } while (nextLengthValue <= 0 && hasNextValue)
        }
    }

    private fun moveToNextRlw(): Boolean {
        while (!runningHasNext() && !literalHasNext()) {
            if (!ewahIter.hasNext()) return nextBitValue != null
            setRlw(ewahIter.next())
            updateNext()
        }
        return true
    }

    private fun setRlw(rlw: RunningLengthWord) {
        runningLength = minOf(sizeInBits, position + WORD_BITS * rlw.runningLength.toInt())
        runningBit = rlw.runningBit
        wordPosition = ewahIter.literalWords()
        wordLength = wordPosition + rlw.numberOfLiteralWords
    }

    private fun runningHasNext(): Boolean = position < runningLength

    private fun literalHasNext(): Boolean {
        while (word == 0L && wordMask == 0L && wordPosition < wordLength) {
            word = buffer.getWord(wordPosition++)
            wordMask = 1L
        }
        return (word != 0L || wordMask != 0L || !ewahIter.hasNext()) && position < sizeInBits
    }

    private fun updateNext() {
        if (runningHasNext()) {
            if (nextBitValue == null || nextBitValue == runningBit) {
                nextBitValue = runningBit
                val offset = runningLength - position
                nextLengthValue += offset
                position += offset
                updateNext()
            }
        } else if (literalHasNext()) {
            val b = (word and wordMask) != 0L
            if (nextBitValue == null || nextBitValue == b) {
                nextBitValue = b
                nextLengthValue++
                position += 1
                word = word and wordMask.inv()
                wordMask = wordMask shl 1
                updateNext()
            }
        } else {
            moveToNextRlw()
        }
    }
}
