/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

/** The number of bits in a word. */
internal const val WORD_BITS: Int = 64

/** The bits of this word in reverse order, as Java's `Long.reverse`. */
internal fun Long.reverseBits(): Long {
    var i = this
    i = ((i and 0x5555555555555555L) shl 1) or ((i ushr 1) and 0x5555555555555555L)
    i = ((i and 0x3333333333333333L) shl 2) or ((i ushr 2) and 0x3333333333333333L)
    i = ((i and 0x0f0f0f0f0f0f0f0fL) shl 4) or ((i ushr 4) and 0x0f0f0f0f0f0f0f0fL)
    i = ((i and 0x00ff00ff00ff00ffL) shl 8) or ((i ushr 8) and 0x00ff00ff00ff00ffL)
    return (i shl 48) or ((i and 0xffff0000L) shl 16) or ((i ushr 16) and 0xffff0000L) or (i ushr 48)
}

/** The set bits of a bitmap in ascending order. */
internal class SetBitIterator(private val ewahIter: EwahIterator) : IntIterator() {
    private val buffer: Buffer = ewahIter.buffer()
    private var position = 0
    private var runningLength = 0
    private var word = 0L
    private var wordPosition = 0
    private var wordLength = 0
    private var literalPosition = 0
    private var hasNextValue: Boolean = moveToNext()

    private fun moveToNext(): Boolean {
        while (!runningHasNext() && !literalHasNext()) {
            if (!ewahIter.hasNext()) return false
            setRunningLengthWord(ewahIter.next())
        }
        return true
    }

    override fun hasNext(): Boolean = hasNextValue

    override fun nextInt(): Int {
        if (!hasNextValue) throw NoSuchElementException()
        val answer: Int
        if (runningHasNext()) {
            answer = position++
        } else {
            val t = word and -word
            answer = literalPosition + (t - 1).countOneBits()
            word = word xor t
        }
        hasNextValue = moveToNext()
        return answer
    }

    private fun setRunningLengthWord(rlw: RunningLengthWord) {
        runningLength = WORD_BITS * rlw.runningLength.toInt() + position
        if (!rlw.runningBit) position = runningLength
        wordPosition = ewahIter.literalWords()
        wordLength = wordPosition + rlw.numberOfLiteralWords
    }

    private fun runningHasNext(): Boolean = position < runningLength

    private fun literalHasNext(): Boolean {
        while (word == 0L && wordPosition < wordLength) {
            word = buffer.getWord(wordPosition++)
            literalPosition = position
            position += WORD_BITS
        }
        return word != 0L
    }
}

/** The set bits of a bitmap in descending order. */
internal class ReverseSetBitIterator(
    private val ewahIter: ReverseEwahIterator,
    private val sizeInBits: Int,
) : IntIterator() {
    private val buffer: Buffer = ewahIter.buffer()
    private var position = 0
    private var runningBit = false
    private var runningLength = sizeInBits - 1
    private var word = 0L
    private var wordPosition = 0
    private var wordLength = 0
    private var literalPosition = 0
    private var hasNextValue: Boolean = moveToPreviousRlw()

    override fun hasNext(): Boolean = hasNextValue

    override fun nextInt(): Int {
        if (!hasNextValue) throw NoSuchElementException()
        val answer: Int
        if (literalHasNext()) {
            val t = word and -word
            answer = literalPosition - (t - 1).countOneBits()
            word = word xor t
        } else {
            answer = position--
        }
        hasNextValue = moveToPreviousRlw()
        return answer
    }

    private fun moveToPreviousRlw(): Boolean {
        while (!literalHasNext() && !runningHasNext()) {
            if (!ewahIter.hasPrevious()) return false
            setRlw(ewahIter.previous())
        }
        return true
    }

    private fun setRlw(rlw: RunningLengthWord) {
        wordLength = rlw.numberOfLiteralWords
        wordPosition = ewahIter.position()
        position = runningLength
        runningLength = (runningLength - WORD_BITS * (rlw.runningLength + wordLength)).toInt()
        if (position == sizeInBits - 1) {
            val usedBitsInLast = sizeInBits % WORD_BITS
            if (usedBitsInLast > 0) {
                runningLength += WORD_BITS - usedBitsInLast
                if (wordLength > 0) {
                    word = buffer.getWord(wordPosition + wordLength--).reverseBits()
                    word = word ushr (WORD_BITS - usedBitsInLast)
                    literalPosition = position
                    position -= usedBitsInLast
                }
            }
        }
        runningBit = rlw.runningBit
    }

    private fun runningHasNext(): Boolean = runningBit && runningLength < position

    private fun literalHasNext(): Boolean {
        while (word == 0L && wordLength > 0) {
            word = buffer.getWord(wordPosition + wordLength--).reverseBits()
            literalPosition = position
            position -= WORD_BITS
        }
        return word != 0L
    }
}

/** The unset bits of a bitmap, below its size in bits, in ascending order. */
internal class UnsetBitIterator(
    private val ewahIter: EwahIterator,
    private val sizeInBits: Int,
) : IntIterator() {
    private val buffer: Buffer = ewahIter.buffer()
    private var position = 0
    private var runningLength = 0
    private var word = 0L
    private var wordPosition = 0
    private var wordLength = 0
    private var literalPosition = 0
    private var hasNextValue: Boolean = moveToNext()

    private fun moveToNext(): Boolean {
        while (!runningHasNext() && !literalHasNext()) {
            if (!ewahIter.hasNext()) return false
            setRunningLengthWord(ewahIter.next())
        }
        return true
    }

    override fun hasNext(): Boolean = hasNextValue

    override fun nextInt(): Int {
        if (!hasNextValue) throw NoSuchElementException()
        val answer: Int
        if (runningHasNext()) {
            answer = position++
        } else {
            val t = word and -word
            answer = literalPosition + (t - 1).countOneBits()
            word = word xor t
        }
        hasNextValue = moveToNext()
        return answer
    }

    private fun setRunningLengthWord(rlw: RunningLengthWord) {
        runningLength = minOf(sizeInBits, WORD_BITS * rlw.runningLength.toInt() + position)
        if (rlw.runningBit) position = runningLength
        wordPosition = ewahIter.literalWords()
        wordLength = wordPosition + rlw.numberOfLiteralWords
    }

    private fun runningHasNext(): Boolean = position < runningLength

    private fun literalHasNext(): Boolean {
        while (word == 0L && wordPosition < wordLength) {
            word = buffer.getWord(wordPosition++).inv()
            if (wordPosition == wordLength && !ewahIter.hasNext()) {
                val usedBitsInLast = sizeInBits % WORD_BITS
                if (usedBitsInLast > 0) {
                    word = word and (0L.inv() ushr (WORD_BITS - usedBitsInLast))
                }
            }
            literalPosition = position
            position += WORD_BITS
        }
        return word != 0L
    }
}

/** The set bits under an [IteratingRlw], in ascending order, consuming it as it goes. */
internal class IteratingRlwSetBitIterator(private val parent: IteratingRlw) : IntIterator() {
    private var position = 0
    private var runningLength = 0
    private var word = 0L
    private var wordPosition = 0
    private var wordLength = 0
    private var literalPosition = 0
    private var hasNextValue: Boolean

    init {
        setupForCurrentRunningLengthWord()
        hasNextValue = moveToNext()
    }

    private fun moveToNext(): Boolean {
        while (!runningHasNext() && !literalHasNext()) {
            if (parent.next()) setupForCurrentRunningLengthWord() else return false
        }
        return true
    }

    override fun hasNext(): Boolean = hasNextValue

    override fun nextInt(): Int {
        if (!hasNextValue) throw NoSuchElementException()
        val answer: Int
        if (runningHasNext()) {
            answer = position++
        } else {
            val t = word and -word
            answer = literalPosition + (t - 1).countOneBits()
            word = word xor t
        }
        hasNextValue = moveToNext()
        return answer
    }

    private fun setupForCurrentRunningLengthWord() {
        runningLength = WORD_BITS * parent.runningLength.toInt() + position
        if (!parent.runningBit) position = runningLength
        wordPosition = 0
        wordLength = parent.numberOfLiteralWords
    }

    private fun runningHasNext(): Boolean = position < runningLength

    private fun literalHasNext(): Boolean {
        while (word == 0L && wordPosition < wordLength) {
            word = parent.literalWordAt(wordPosition++)
            literalPosition = position
            position += WORD_BITS
        }
        return word != 0L
    }
}
