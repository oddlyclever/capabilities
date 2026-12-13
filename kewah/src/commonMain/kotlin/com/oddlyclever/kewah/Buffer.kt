/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

/**
 * The words of a compressed bitmap: its running-length words and the literal words that follow each one.
 *
 * An interface, as in JavaEWAH, so that a bitmap can later be laid over memory it does not own.
 */
internal interface Buffer {
    /** The number of words in use. */
    fun sizeInWords(): Int

    /** Grows the storage, if needed, so that [capacity] words fit. */
    fun ensureCapacity(capacity: Int)

    fun getWord(position: Int): Long

    fun getLastWord(): Long

    /** Resets the buffer to one zero word. Stale words beyond it may remain and are overwritten as words are added. */
    fun clear()

    /** Shrinks the storage to the words in use. */
    fun trim()

    fun setWord(position: Int, word: Long)

    fun setLastWord(word: Long)

    fun pushBack(word: Long)

    /** Appends [number] words of [buffer], starting at [start]. */
    fun pushBack(buffer: Buffer, start: Int, number: Int)

    /** Appends [number] words of [buffer], starting at [start], each negated. */
    fun negativePushBack(buffer: Buffer, start: Int, number: Int)

    fun removeLastWord()

    fun negateWord(position: Int)

    fun andWord(position: Int, mask: Long)

    fun orWord(position: Int, mask: Long)

    fun andLastWord(mask: Long)

    fun orLastWord(mask: Long)

    /** Inserts [length] words at [position]. The inserted words may hold stale data. */
    fun expand(position: Int, length: Int)

    /** Removes [length] words at [position], clearing the words freed at the end. */
    fun collapse(position: Int, length: Int)

    fun copy(): Buffer

    /** Exchanges this buffer's contents with [other]'s. */
    fun swap(other: Buffer)
}

/** The ordinary [Buffer]: a growable array of words. */
internal class LongArrayBuffer(bufferSize: Int = DEFAULT_BUFFER_SIZE) : Buffer {
    private var buffer: LongArray = LongArray(if (bufferSize < 1) 1 else bufferSize)
    private var actualSizeInWords: Int = 1

    /** Builds a buffer holding exactly [words]. */
    constructor(words: LongArray, size: Int) : this(1) {
        buffer = if (words.isEmpty()) LongArray(1) else words
        actualSizeInWords = size
    }

    override fun sizeInWords(): Int = actualSizeInWords

    override fun ensureCapacity(capacity: Int) {
        resizeBuffer(capacity - actualSizeInWords)
    }

    override fun getWord(position: Int): Long = buffer[position]

    override fun getLastWord(): Long = getWord(actualSizeInWords - 1)

    override fun clear() {
        actualSizeInWords = 1
        buffer[0] = 0
    }

    override fun trim() {
        buffer = buffer.copyOf(actualSizeInWords)
    }

    override fun setWord(position: Int, word: Long) {
        buffer[position] = word
    }

    override fun setLastWord(word: Long) {
        setWord(actualSizeInWords - 1, word)
    }

    override fun pushBack(word: Long) {
        resizeBuffer(1)
        buffer[actualSizeInWords++] = word
    }

    override fun pushBack(buffer: Buffer, start: Int, number: Int) {
        resizeBuffer(number)
        if (buffer is LongArrayBuffer) {
            buffer.buffer.copyInto(this.buffer, actualSizeInWords, start, start + number)
        } else {
            for (i in 0 until number) {
                this.buffer[actualSizeInWords + i] = buffer.getWord(start + i)
            }
        }
        actualSizeInWords += number
    }

    override fun negativePushBack(buffer: Buffer, start: Int, number: Int) {
        resizeBuffer(number)
        for (i in 0 until number) {
            this.buffer[actualSizeInWords + i] = buffer.getWord(start + i).inv()
        }
        actualSizeInWords += number
    }

    override fun removeLastWord() {
        setWord(--actualSizeInWords, 0L)
    }

    override fun negateWord(position: Int) {
        buffer[position] = buffer[position].inv()
    }

    override fun andWord(position: Int, mask: Long) {
        buffer[position] = buffer[position] and mask
    }

    override fun orWord(position: Int, mask: Long) {
        buffer[position] = buffer[position] or mask
    }

    override fun andLastWord(mask: Long) {
        andWord(actualSizeInWords - 1, mask)
    }

    override fun orLastWord(mask: Long) {
        orWord(actualSizeInWords - 1, mask)
    }

    override fun expand(position: Int, length: Int) {
        resizeBuffer(length)
        buffer.copyInto(buffer, position + length, position, actualSizeInWords)
        actualSizeInWords += length
    }

    override fun collapse(position: Int, length: Int) {
        buffer.copyInto(buffer, position, position + length, actualSizeInWords)
        for (i in 0 until length) {
            removeLastWord()
        }
    }

    override fun copy(): LongArrayBuffer = LongArrayBuffer(buffer.copyOf(), actualSizeInWords)

    override fun swap(other: Buffer) {
        if (other is LongArrayBuffer) {
            val tmp = buffer
            buffer = other.buffer
            other.buffer = tmp
            val tmp2 = actualSizeInWords
            actualSizeInWords = other.actualSizeInWords
            other.actualSizeInWords = tmp2
        } else {
            val tmp = LongArray(other.sizeInWords()) { other.getWord(it) }
            val tmp2 = other.sizeInWords()
            other.clear()
            other.removeLastWord()
            other.pushBack(this, 0, sizeInWords())
            buffer = tmp
            actualSizeInWords = tmp2
        }
    }

    /** Grows the storage if [number] more words would not fit. */
    private fun resizeBuffer(number: Int) {
        val size = newSizeInWords(number)
        if (size >= buffer.size) {
            buffer = buffer.copyOf(size)
        }
    }

    /** The storage size needed once [number] words are added. */
    private fun newSizeInWords(number: Int): Int {
        var size = actualSizeInWords + number
        if (size >= buffer.size) {
            size = if (size < 32768) {
                size * 2
            } else if (size * 3 / 2 < size) {
                Int.MAX_VALUE
            } else {
                size * 3 / 2
            }
        }
        return size
    }

    companion object {
        /** The default allocation, in words, when a bitmap is constructed. */
        const val DEFAULT_BUFFER_SIZE: Int = 4
    }
}
