/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

/**
 * Lazy aggregation over [IteratingRlw] cursors: JavaEWAH's `IteratorAggregation`. The public entry points are
 * [IteratingRlw.and], [IteratingRlw.or], [IteratingRlw.xor] and [IteratingRlw.inv]; this holds the work they share
 * with the eager, buffered aggregation in [FastAggregation].
 */
internal object IteratorAggregation {

    /** The complement of [x], word by word, over the words [x] covers. */
    fun not(x: IteratingRlw): IteratingRlw = NotIteratingRlw(x)

    fun bufferedAnd(bufferWords: Int, cursors: List<IteratingRlw>): IteratingRlw = when (cursors.size) {
        0 -> EwahBitmap().iteratingRlw()
        1 -> cursors[0]
        else -> BufferedIterator(BufferedAndChunks(cursors.toMutableList(), bufferWords))
    }

    fun bufferedOr(bufferWords: Int, cursors: List<IteratingRlw>): IteratingRlw = when (cursors.size) {
        0 -> EwahBitmap().iteratingRlw()
        1 -> cursors[0]
        else -> BufferedIterator(BufferedOrChunks(cursors.toMutableList(), bufferWords, xor = false))
    }

    fun bufferedXor(bufferWords: Int, cursors: List<IteratingRlw>): IteratingRlw = when (cursors.size) {
        0 -> EwahBitmap().iteratingRlw()
        1 -> cursors[0]
        else -> BufferedIterator(BufferedOrChunks(cursors.toMutableList(), bufferWords, xor = true))
    }

    /** Writes up to [max] words of [i] into [container], consuming them, and returns how many it wrote. */
    fun discharge(container: BitmapStorage, i: IteratingRlw, max: Long): Long {
        var counter = 0L
        while (i.size > 0 && counter < max) {
            var l1 = i.runningLength
            if (l1 > 0) {
                if (l1 + counter > max) l1 = max - counter
                container.addStreamOfEmptyWords(i.runningBit, l1)
                counter += l1
            }
            var l = i.numberOfLiteralWords.toLong()
            if (l + counter > max) l = max - counter
            for (k in 0 until l.toInt()) container.addWord(i.literalWordAt(k))
            counter += l
            i.discardFirstWords(l + l1)
        }
        return counter
    }

    /**
     * Writes the `and` of [rlwi] and [rlwj] into [container], consuming both, until either runs out or roughly
     * [desiredRlwCount] words have been written. Both cursors always advance by the same number of words.
     */
    fun andToContainer(container: BitmapStorage, desiredRlwCount: Int, rlwi: IteratingRlw, rlwj: IteratingRlw) {
        var desired = desiredRlwCount
        while (rlwi.size > 0 && rlwj.size > 0 && desired-- > 0) {
            while (rlwi.runningLength > 0 || rlwj.runningLength > 0) {
                val iIsPrey = rlwi.runningLength < rlwj.runningLength
                val prey = if (iIsPrey) rlwi else rlwj
                val predator = if (iIsPrey) rlwj else rlwi
                if (!predator.runningBit) {
                    container.addStreamOfEmptyWords(false, predator.runningLength)
                    prey.discardFirstWords(predator.runningLength)
                    predator.discardFirstWords(predator.runningLength)
                } else {
                    val index = discharge(container, prey, predator.runningLength)
                    container.addStreamOfEmptyWords(false, predator.runningLength - index)
                    predator.discardFirstWords(predator.runningLength)
                }
            }
            val nbreLiteral = minOf(rlwi.numberOfLiteralWords, rlwj.numberOfLiteralWords)
            if (nbreLiteral > 0) {
                desired -= nbreLiteral
                for (k in 0 until nbreLiteral) container.addWord(rlwi.literalWordAt(k) and rlwj.literalWordAt(k))
                rlwi.discardFirstWords(nbreLiteral.toLong())
                rlwj.discardFirstWords(nbreLiteral.toLong())
            }
        }
    }

    /** ORs the next words of [i] into [bitmap], consuming them, and returns how many words of [bitmap] it reached. */
    fun inplaceOr(bitmap: LongArray, i: IteratingRlw): Int = inplace(bitmap, i, Op.Or)

    /** XORs the next words of [i] into [bitmap], consuming them, and returns how many words of [bitmap] it reached. */
    fun inplaceXor(bitmap: LongArray, i: IteratingRlw): Int = inplace(bitmap, i, Op.Xor)

    /** ANDs the next words of [i] into [bitmap], consuming them, and returns how many words of [bitmap] it reached. */
    fun inplaceAnd(bitmap: LongArray, i: IteratingRlw): Int = inplace(bitmap, i, Op.And)

    private enum class Op { And, Or, Xor }

    /** What a run of empty words of [bit] does to a word of the buffer. */
    private fun applyRun(bitmap: LongArray, from: Int, to: Int, bit: Boolean, op: Op) {
        when (op) {
            Op.Or -> if (bit) bitmap.fill(0L.inv(), from, to)
            Op.Xor -> if (bit) for (k in from until to) bitmap[k] = bitmap[k].inv()
            Op.And -> if (!bit) bitmap.fill(0L, from, to)
        }
    }

    private fun applyLiteral(bitmap: LongArray, at: Int, word: Long, op: Op) {
        bitmap[at] = when (op) {
            Op.Or -> bitmap[at] or word
            Op.Xor -> bitmap[at] xor word
            Op.And -> bitmap[at] and word
        }
    }

    /** JavaEWAH's `inplaceor`, `inplacexor` and `inplaceand`, which differ only in the operation. */
    private fun inplace(bitmap: LongArray, i: IteratingRlw, op: Op): Int {
        var pos = 0
        while (true) {
            val s = i.size
            if (s <= 0) return pos
            if (pos + s < bitmap.size) {
                val l = i.runningLength.toInt()
                applyRun(bitmap, pos, pos + l, i.runningBit, op)
                pos += l
                val lr = i.numberOfLiteralWords
                for (k in 0 until lr) applyLiteral(bitmap, pos++, i.literalWordAt(k), op)
                if (!i.next()) return pos
            } else {
                val howMany = bitmap.size - pos
                val l = i.runningLength.toInt()
                if (pos + l > bitmap.size) {
                    applyRun(bitmap, pos, bitmap.size, i.runningBit, op)
                    i.discardFirstWords(howMany.toLong())
                    return bitmap.size
                }
                applyRun(bitmap, pos, pos + l, i.runningBit, op)
                pos += l
                var k = 0
                while (pos < bitmap.size) applyLiteral(bitmap, pos++, i.literalWordAt(k++), op)
                i.discardFirstWords(howMany.toLong())
                return pos
            }
        }
    }
}

/** The complement of a cursor's words. */
private class NotIteratingRlw(private val x: IteratingRlw) : IteratingRlw {
    override fun next(): Boolean = x.next()

    override fun literalWordAt(index: Int): Long = x.literalWordAt(index).inv()

    override val numberOfLiteralWords: Int get() = x.numberOfLiteralWords

    override val runningBit: Boolean get() = !x.runningBit

    override val runningLength: Long get() = x.runningLength

    override val size: Long get() = x.size

    override fun discardFirstWords(x: Long) = this.x.discardFirstWords(x)

    override fun discardLiteralWords(x: Long) = this.x.discardLiteralWords(x)

    override fun discardRunningWords() = x.discardRunningWords()

    override fun copy(): IteratingRlw = NotIteratingRlw(x.copy())
}

/**
 * A source of the words of a lazy aggregate, a buffer at a time: JavaEWAH's `CloneableIterator<EWAHIterator>`.
 *
 * Each [next] returns a new bitmap that is never changed afterwards, so that a copy of a cursor reading it can share
 * it. JavaEWAH reuses one buffer, which is why it cannot copy these cursors.
 */
internal interface WordChunks {
    fun hasNext(): Boolean

    fun next(): EwahBitmap

    fun copy(): WordChunks
}

/** The `or` or the `xor` of many cursors, a buffer of [bufferWords] words at a time. */
private class BufferedOrChunks(
    private val cursors: MutableList<IteratingRlw>,
    private val bufferWords: Int,
    private val xor: Boolean,
) : WordChunks {
    private val hardBitmap = LongArray(bufferWords)

    override fun hasNext(): Boolean = cursors.isNotEmpty()

    override fun next(): EwahBitmap {
        val buffer = EwahBitmap()
        var effective = 0
        val i = cursors.iterator()
        while (i.hasNext()) {
            val rlw = i.next()
            if (rlw.size > 0) {
                val eff = if (xor) IteratorAggregation.inplaceXor(hardBitmap, rlw) else IteratorAggregation.inplaceOr(hardBitmap, rlw)
                if (eff > effective) effective = eff
            } else {
                i.remove()
            }
        }
        for (k in 0 until effective) buffer.addWord(hardBitmap[k])
        hardBitmap.fill(0L)
        return buffer
    }

    override fun copy(): WordChunks = BufferedOrChunks(cursors.mapTo(ArrayList()) { it.copy() }, bufferWords, xor)
}

/**
 * The `and` of many cursors, about [bufferWords] words per cursor at a time.
 *
 * Each buffer is the `and` of the first two cursors over some stretch of words, then of each further cursor over
 * exactly that stretch. JavaEWAH lets a further cursor's run of empty words carry on past the end of the buffer,
 * consuming words the next buffer needed, so its result is wrong for three or more cursors when the buffer is
 * shorter than such a run; here each further cursor gives up only as many words as the buffer holds.
 */
private class BufferedAndChunks(
    private val cursors: MutableList<IteratingRlw>,
    private val bufferWords: Int,
) : WordChunks {

    override fun hasNext(): Boolean = cursors.isNotEmpty()

    override fun next(): EwahBitmap {
        var buffer = EwahBitmap()
        IteratorAggregation.andToContainer(buffer.storage, bufferWords * cursors.size, cursors[0], cursors[1])
        if (cursors.size > 2) {
            val words = buffer.sizeInBits.toLong() / EwahBitmap.WORD_IN_BITS
            var tmp = EwahBitmap()
            val stretch = EwahBitmap()
            for (k in 2 until cursors.size) {
                stretch.clear()
                IteratorAggregation.discharge(stretch.storage, cursors[k], words)
                IteratorAggregation.andToContainer(tmp.storage, Int.MAX_VALUE, buffer.iteratingRlw(), stretch.iteratingRlw())
                val swap = buffer
                buffer = tmp
                tmp = swap
                tmp.clear()
            }
        }
        if (cursors.any { it.size == 0L }) cursors.clear()
        return buffer
    }

    override fun copy(): WordChunks = BufferedAndChunks(cursors.mapTo(ArrayList()) { it.copy() }, bufferWords)
}

/** A cursor over the words a [WordChunks] produces, one buffer after another: JavaEWAH's `BufferedIterator`. */
internal class BufferedIterator private constructor(
    private var current: IteratingBufferedRunningLengthWord,
    private val chunks: WordChunks,
) : IteratingRlw {

    constructor(chunks: WordChunks) : this(
        IteratingBufferedRunningLengthWord(if (chunks.hasNext()) chunks.next() else EwahBitmap()),
        chunks,
    ) {
        skipExhausted()
    }

    /** Moves past running-length words that hold no words, so that [size] is zero only at the end. */
    private fun skipExhausted() {
        while (current.size == 0L && next()) {
            // Keep moving.
        }
    }

    override fun discardFirstWords(x: Long) {
        var remaining = x
        while (remaining > 0) {
            val s = current.size
            if (s == 0L) {
                if (!next()) return
                continue
            }
            val step = minOf(s, remaining)
            current.discardFirstWords(step)
            remaining -= step
        }
        skipExhausted()
    }

    override fun discardLiteralWords(x: Long) {
        current.discardLiteralWords(x)
        skipExhausted()
    }

    override fun discardRunningWords() {
        current.discardRunningWords()
        skipExhausted()
    }

    override fun next(): Boolean {
        if (current.next()) return true
        if (!chunks.hasNext()) return false
        current = IteratingBufferedRunningLengthWord(chunks.next())
        return true
    }

    override fun literalWordAt(index: Int): Long = current.literalWordAt(index)

    override val numberOfLiteralWords: Int get() = current.numberOfLiteralWords

    override val runningBit: Boolean get() = current.runningBit

    override val runningLength: Long get() = current.runningLength

    override val size: Long get() = current.size

    override fun copy(): IteratingRlw = BufferedIterator(current.copy(), chunks.copy())
}
