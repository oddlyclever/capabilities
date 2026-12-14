/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

/**
 * A cursor over a compressed bitmap's words, one running-length word at a time: a run of [runningLength] empty words
 * of [runningBit], followed by [numberOfLiteralWords] literal words.
 *
 * It is the low-level way to walk a bitmap without decompressing it. Consuming words with the `discard` functions
 * moves the cursor; [copy] makes an independent cursor at the same place.
 *
 * Cursors are also what lazy aggregation works on: [IteratingRlw.and], [IteratingRlw.or] and [IteratingRlw.xor]
 * combine many cursors into one, [inv] complements one, and [toEwahBitmap], [cardinality] and [iterator] read what
 * remains under one.
 */
public interface IteratingRlw {
    /** Moves to the next running-length word, returning `false` when there is none. */
    public fun next(): Boolean

    /** The literal word at [index] among the current word's literal words. */
    public fun literalWordAt(index: Int): Long

    /** The number of literal words after the current run. */
    public val numberOfLiteralWords: Int

    /** The value of the bits in the current run of empty words. */
    public val runningBit: Boolean

    /** The number of empty words in the current run. */
    public val runningLength: Long

    /** The number of uncompressed words left in the current running-length word: the run plus the literal words. */
    public val size: Long

    /** Consumes [x] words from the front, moving on to later running-length words as needed. */
    public fun discardFirstWords(x: Long)

    /** Consumes [x] literal words of the current running-length word. */
    public fun discardLiteralWords(x: Long)

    /** Consumes the current run of empty words. */
    public fun discardRunningWords()

    /** An independent cursor at the same position. */
    public fun copy(): IteratingRlw

    /**
     * Lazy aggregation: the `and`, `or` and `xor` of many cursors, as a cursor that computes its words a buffer at a
     * time as it is read. Nothing is computed until the result is read, the result can itself be aggregated, and
     * reading it consumes the cursors it was made from. JavaEWAH's `IteratorAggregation`.
     *
     * With no cursors the result is an empty cursor, and with one it is that cursor. The words run as far as the
     * cursors do: for `and`, until the shortest ends; for `or` and `xor`, until the longest ends.
     */
    public companion object {
        /** The buffer size, in words, that the buffered aggregations use unless told otherwise: JavaEWAH's. */
        public const val DEFAULT_BUFFER_WORDS: Int = 65_536

        /**
         * The `and` of [cursors], about [bufferWords] words of each at a time.
         *
         * @throws KewahException when [bufferWords] is less than one.
         */
        @Throws(KewahException::class)
        public fun and(vararg cursors: IteratingRlw, bufferWords: Int = DEFAULT_BUFFER_WORDS): IteratingRlw =
            and(cursors.asList(), bufferWords)

        /**
         * The `and` of [cursors], about [bufferWords] words of each at a time.
         *
         * @throws KewahException when [bufferWords] is less than one.
         */
        @Throws(KewahException::class)
        public fun and(cursors: Iterable<IteratingRlw>, bufferWords: Int = DEFAULT_BUFFER_WORDS): IteratingRlw =
            IteratorAggregation.bufferedAnd(checkBuffer(bufferWords), cursors.toList())

        /**
         * The `or` of [cursors], [bufferWords] words at a time.
         *
         * @throws KewahException when [bufferWords] is less than one.
         */
        @Throws(KewahException::class)
        public fun or(vararg cursors: IteratingRlw, bufferWords: Int = DEFAULT_BUFFER_WORDS): IteratingRlw =
            or(cursors.asList(), bufferWords)

        /**
         * The `or` of [cursors], [bufferWords] words at a time.
         *
         * @throws KewahException when [bufferWords] is less than one.
         */
        @Throws(KewahException::class)
        public fun or(cursors: Iterable<IteratingRlw>, bufferWords: Int = DEFAULT_BUFFER_WORDS): IteratingRlw =
            IteratorAggregation.bufferedOr(checkBuffer(bufferWords), cursors.toList())

        /**
         * The `xor` of [cursors], [bufferWords] words at a time.
         *
         * @throws KewahException when [bufferWords] is less than one.
         */
        @Throws(KewahException::class)
        public fun xor(vararg cursors: IteratingRlw, bufferWords: Int = DEFAULT_BUFFER_WORDS): IteratingRlw =
            xor(cursors.asList(), bufferWords)

        /**
         * The `xor` of [cursors], [bufferWords] words at a time.
         *
         * @throws KewahException when [bufferWords] is less than one.
         */
        @Throws(KewahException::class)
        public fun xor(cursors: Iterable<IteratingRlw>, bufferWords: Int = DEFAULT_BUFFER_WORDS): IteratingRlw =
            IteratorAggregation.bufferedXor(checkBuffer(bufferWords), cursors.toList())

        private fun checkBuffer(bufferWords: Int): Int {
            if (bufferWords < 1) throw KewahException("A buffer needs at least one word, not $bufferWords")
            return bufferWords
        }
    }
}

/** The [IteratingRlw] over a bitmap's buffer. */
internal class IteratingBufferedRunningLengthWord private constructor(
    private var iterator: EwahIterator,
    private var brlw: BufferedRunningLengthWord,
    private val buffer: Buffer,
    private var literalWordStartPosition: Int,
) : IteratingRlw {

    constructor(iterator: EwahIterator) : this(iterator, BufferedRunningLengthWord(iterator.next()), iterator.buffer(), 0) {
        literalWordStartPosition = iterator.literalWords() + brlw.literalWordOffset
    }

    constructor(bitmap: EwahBitmap) : this(bitmap.ewahIterator())

    override fun discardFirstWords(x: Long) {
        var remaining = x
        while (remaining > 0) {
            if (brlw.runningLength > remaining) {
                brlw.runningLength -= remaining
                return
            }
            remaining -= brlw.runningLength
            brlw.runningLength = 0
            val toDiscard = if (remaining > brlw.numberOfLiteralWords) brlw.numberOfLiteralWords.toLong() else remaining
            literalWordStartPosition += toDiscard.toInt()
            brlw.numberOfLiteralWords = (brlw.numberOfLiteralWords - toDiscard).toInt()
            remaining -= toDiscard
            if (remaining > 0 || brlw.size() == 0L) {
                if (!iterator.hasNext()) break
                brlw.reset(iterator.next())
                literalWordStartPosition = iterator.literalWords()
            }
        }
    }

    override fun discardLiteralWords(x: Long) {
        literalWordStartPosition = (literalWordStartPosition + x).toInt()
        brlw.numberOfLiteralWords = (brlw.numberOfLiteralWords - x).toInt()
        if (brlw.numberOfLiteralWords == 0) {
            if (!iterator.hasNext()) return
            brlw.reset(iterator.next())
            literalWordStartPosition = iterator.literalWords()
        }
    }

    override fun discardRunningWords() {
        brlw.runningLength = 0
        if (brlw.numberOfLiteralWords == 0) next()
    }

    override fun next(): Boolean {
        if (!iterator.hasNext()) {
            brlw.numberOfLiteralWords = 0
            brlw.runningLength = 0
            return false
        }
        brlw.reset(iterator.next())
        literalWordStartPosition = iterator.literalWords()
        return true
    }

    /** Writes up to [max] words into [container], returning how many it wrote. */
    fun discharge(container: BitmapStorage, max: Long): Long {
        var index = 0L
        while (true) {
            if (index + runningLength > max) {
                val offset = (max - index).toInt()
                container.addStreamOfEmptyWords(runningBit, offset.toLong())
                brlw.runningLength -= offset
                return max
            }
            container.addStreamOfEmptyWords(runningBit, runningLength)
            index += runningLength
            if (numberOfLiteralWords + index > max) {
                val offset = (max - index).toInt()
                writeLiteralWords(offset, container)
                brlw.runningLength = 0
                brlw.numberOfLiteralWords -= offset
                literalWordStartPosition += offset
                return max
            }
            writeLiteralWords(numberOfLiteralWords, container)
            index += numberOfLiteralWords
            if (!next()) break
        }
        return index
    }

    /** Writes up to [max] words into [container], negated, returning how many it wrote. */
    fun dischargeNegated(container: BitmapStorage, max: Long): Long {
        var index = 0L
        while (index < max && size > 0) {
            var pl = runningLength
            if (index + pl > max) pl = max - index
            container.addStreamOfEmptyWords(!runningBit, pl)
            index += pl
            var pd = numberOfLiteralWords
            if (pd + index > max) pd = (max - index).toInt()
            writeNegatedLiteralWords(pd, container)
            discardFirstWords(pl + pd)
            index += pd
        }
        return index
    }

    /** Writes the rest as empty words of zeros. */
    fun dischargeAsEmpty(container: BitmapStorage) {
        while (size > 0) {
            container.addStreamOfEmptyWords(false, size)
            discardFirstWords(size)
        }
    }

    /** Writes everything that remains into [container]. */
    fun discharge(container: BitmapStorage) {
        brlw.literalWordOffset = literalWordStartPosition - iterator.literalWords()
        discharge(brlw, iterator, container)
    }

    override fun literalWordAt(index: Int): Long = buffer.getWord(literalWordStartPosition + index)

    override val numberOfLiteralWords: Int get() = brlw.numberOfLiteralWords

    override val runningBit: Boolean get() = brlw.runningBit

    override val runningLength: Long get() = brlw.runningLength

    override val size: Long get() = brlw.size()

    fun writeLiteralWords(numWords: Int, container: BitmapStorage) {
        container.addStreamOfLiteralWords(buffer, literalWordStartPosition, numWords)
    }

    fun writeNegatedLiteralWords(numWords: Int, container: BitmapStorage) {
        container.addStreamOfNegatedLiteralWords(buffer, literalWordStartPosition, numWords)
    }

    override fun copy(): IteratingBufferedRunningLengthWord =
        IteratingBufferedRunningLengthWord(iterator.copy(), brlw.copy(), buffer, literalWordStartPosition)

    private companion object {
        fun discharge(initialWord: BufferedRunningLengthWord, iterator: EwahIterator, container: BitmapStorage) {
            var runningLengthWord = initialWord
            while (true) {
                val runningLength = runningLengthWord.runningLength
                container.addStreamOfEmptyWords(runningLengthWord.runningBit, runningLength)
                container.addStreamOfLiteralWords(
                    iterator.buffer(),
                    iterator.literalWords() + runningLengthWord.literalWordOffset,
                    runningLengthWord.numberOfLiteralWords,
                )
                if (!iterator.hasNext()) break
                runningLengthWord = BufferedRunningLengthWord(iterator.next())
            }
        }
    }
}
