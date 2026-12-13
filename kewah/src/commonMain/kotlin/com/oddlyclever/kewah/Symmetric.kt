/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

/*
 * Symmetric Boolean functions over many bitmaps: JavaEWAH's `symmetric` package. A symmetric function's value at a
 * position depends only on how many of the bitmaps have that position set, so the bitmaps can be merged as runs: for
 * each stretch of words where every bitmap is in one run, the function sees how many are all ones, how many are
 * literal, and writes the stretch. The threshold function, "set in at least k of them", is the one JavaEWAH ships, and
 * the public entry point is [EwahBitmap.threshold].
 */

/** An algorithm that evaluates a symmetric function over many bitmaps: JavaEWAH's `BitmapSymmetricAlgorithm`. */
internal interface BitmapSymmetricAlgorithm {
    fun symmetric(f: UpdateableBitmapFunction, out: BitmapStorage, set: List<EwahBitmap>)
}

/** Merges the bitmaps' runs through a heap ordered by where each current run ends: JavaEWAH's `RunningBitmapMerge`. */
internal object RunningBitmapMerge : BitmapSymmetricAlgorithm {
    override fun symmetric(f: UpdateableBitmapFunction, out: BitmapStorage, set: List<EwahBitmap>) {
        out.clear()
        val h = PriorityQ<EwahPointer>(set.size, compareBy { it.endOfRun() })
        f.resize(set.size)
        for (k in set.indices) {
            val x = EwahPointer(0, IteratingBufferedRunningLengthWord(set[k]), k)
            if (x.hasNoData()) continue
            f.rw[k] = x
            x.callbackUpdate(f)
            h.toss(x)
        }
        h.buildHeap()
        if (h.isEmpty()) return
        var lasta = 0
        while (true) {
            val a = h.peek().endOfRun()
            f.dispatch(out, lasta, a)
            lasta = a
            while (h.peek().endOfRun() == a) {
                val p = h.peek()
                p.parseNextRun()
                p.callbackUpdate(f)
                if (p.hasNoData()) {
                    h.poll()
                    if (h.isEmpty()) return
                } else {
                    h.percolateDown()
                }
            }
        }
    }
}

/**
 * One bitmap's place in a [RunningBitmapMerge]: its current run, a run of empty words or of literal words, and the word
 * where it ends. JavaEWAH's `EWAHPointer`.
 */
internal class EwahPointer(previousEndRun: Int, val iterator: IteratingBufferedRunningLengthWord, private val pos: Int) {
    private var endrun: Int
    private var isLiteral = false
    private var value = false
    private var dead = false

    init {
        if (iterator.runningLength > 0) {
            endrun = previousEndRun + iterator.runningLength.toInt()
            value = iterator.runningBit
        } else if (iterator.numberOfLiteralWords > 0) {
            isLiteral = true
            endrun = previousEndRun + iterator.numberOfLiteralWords
        } else {
            endrun = previousEndRun
            dead = true
        }
    }

    /** The word at which the current run ends, exclusive. */
    fun endOfRun(): Int = endrun

    /** The word at which the current run begins. */
    fun beginOfRun(): Int =
        if (isLiteral) endrun - iterator.numberOfLiteralWords else (endrun - iterator.runningLength).toInt()

    /** Moves to the next run: the literal words after a run of empty words, or the next running-length word. */
    fun parseNextRun() {
        if (isLiteral || iterator.numberOfLiteralWords == 0) {
            iterator.discardFirstWords(iterator.size)
            if (iterator.runningLength > 0) {
                endrun += iterator.runningLength.toInt()
                isLiteral = false
                value = iterator.runningBit
            } else if (iterator.numberOfLiteralWords > 0) {
                isLiteral = true
                endrun += iterator.numberOfLiteralWords
            } else {
                dead = true
            }
        } else {
            isLiteral = true
            endrun += iterator.numberOfLiteralWords
        }
    }

    /** Whether the bitmap has no words left. */
    fun hasNoData(): Boolean = dead

    /** Tells [f] what this bitmap's current run is. */
    fun callbackUpdate(f: UpdateableBitmapFunction) {
        when {
            dead -> f.setZero(pos)
            isLiteral -> f.setLiteral(pos)
            value -> f.setOne(pos)
            else -> f.setZero(pos)
        }
    }
}

/**
 * A symmetric function that tracks, as the merge moves along, how many bitmaps are in a run of ones ([hammingWeight])
 * and which are in literal words, and writes each stretch with [dispatch]. JavaEWAH's `UpdateableBitmapFunction`.
 */
internal abstract class UpdateableBitmapFunction {
    var rw: Array<EwahPointer?> = arrayOfNulls(0)
    var hammingWeight: Int = 0
    var litWeight: Int = 0
    private var b = BooleanArray(0)
    private val litwlist = MutableBitSet(0)

    /** How many bitmaps are in literal words. */
    val numberOfLiterals: Int get() = litwlist.cardinality

    /** Calls [action] with each bitmap that is in literal words, in input order. */
    inline fun forEachLiteral(action: (EwahPointer) -> Unit) {
        var k = literalAfter(0)
        while (k >= 0) {
            action(rw[k]!!)
            k = literalAfter(k + 1)
        }
    }

    fun literalAfter(from: Int): Int = litwlist.nextSetBit(from)

    fun resize(newSize: Int) {
        rw = rw.copyOf(newSize)
        litwlist.resize(newSize)
        b = b.copyOf(newSize)
    }

    fun setLiteral(pos: Int) {
        if (!litwlist[pos]) {
            litwlist.set(pos)
            litWeight++
            if (b[pos]) {
                b[pos] = false
                --hammingWeight
            }
        }
    }

    fun clearLiteral(pos: Int) {
        if (litwlist[pos]) {
            litwlist.clear(pos)
            litWeight--
        }
    }

    fun setZero(pos: Int) {
        if (b[pos]) {
            b[pos] = false
            --hammingWeight
        } else {
            clearLiteral(pos)
        }
    }

    fun setOne(pos: Int) {
        if (!b[pos]) {
            clearLiteral(pos)
            b[pos] = true
            ++hammingWeight
        }
    }

    /** Writes the words from [runBegin] until [runEnd], over which no bitmap changes run. */
    abstract fun dispatch(out: BitmapStorage, runBegin: Int, runEnd: Int)
}

/** The threshold function: a bit is set where at least [min] of the bitmaps have it. JavaEWAH's `ThresholdFuncBitmap`. */
internal class ThresholdFuncBitmap(private val min: Int) : UpdateableBitmapFunction() {
    private var buffers = LongArray(16)
    private var bufferUsed = 0
    private val bufCounters = IntArray(64)

    override fun dispatch(out: BitmapStorage, runBegin: Int, runEnd: Int) {
        val runLength = runEnd - runBegin
        if (hammingWeight >= min) {
            out.addStreamOfEmptyWords(true, runLength.toLong())
        } else if (litWeight + hammingWeight < min) {
            out.addStreamOfEmptyWords(false, runLength.toLong())
        } else {
            val deficit = min - hammingWeight
            if (deficit == 1) {
                orLiterals(out, runBegin, runLength)
                return
            }
            bufferUsed = numberOfLiterals
            if (bufferUsed == deficit) {
                andLiterals(out, runBegin, runLength)
            } else {
                generalLiterals(deficit, out, runBegin, runLength)
            }
        }
    }

    /** Counts each bit position across the words: JavaEWAH's "scancount". */
    private fun threshold2buf(t: Int, buf: LongArray, bufUsed: Int): Long {
        var result = 0L
        val counters = bufCounters
        counters.fill(0)
        for (k in 0 until bufUsed) {
            var bitset = buf[k]
            while (bitset != 0L) {
                val t2 = bitset and -bitset
                counters[(t2 - 1).countOneBits()]++
                bitset = bitset xor t2
            }
        }
        for (pos in 0 until 64) {
            if (counters[pos] >= t) result = result or (1L shl pos)
        }
        return result
    }

    /** Keeps, for each j, the bits set in at least j + 1 of the words so far: JavaEWAH's "looped" threshold. */
    private fun threshold3(t: Int, buffers: LongArray, bufUsed: Int): Long {
        if (buffers.isEmpty()) return 0
        val v = LongArray(t)
        v[0] = buffers[0]
        for (k in 1 until bufUsed) {
            val c = buffers[k]
            val m = minOf(t - 1, k)
            for (j in m downTo 1) v[j] = v[j] or (c and v[j - 1])
            v[0] = v[0] or c
        }
        return v[t - 1]
    }

    private fun threshold4(t: Int, buf: LongArray, bufUsed: Int): Long {
        if (t >= 128) return threshold2buf(t, buf, bufUsed)
        var b = 0
        for (k in 0 until bufUsed) b += buf[k].countOneBits()
        if (2 * b >= bufUsed * t) return threshold3(t, buf, bufUsed)
        return threshold2buf(t, buf, bufUsed)
    }

    private fun orLiterals(out: BitmapStorage, runBegin: Int, runLength: Int) {
        for (i in 0 until runLength) {
            var w = 0L
            forEachLiteral { r -> w = w or r.iterator.literalWordAt(i + runBegin - r.beginOfRun()) }
            out.addWord(w)
        }
    }

    private fun andLiterals(out: BitmapStorage, runBegin: Int, runLength: Int) {
        for (i in 0 until runLength) {
            var w = 0L.inv()
            forEachLiteral { r -> w = w and r.iterator.literalWordAt(i + runBegin - r.beginOfRun()) }
            out.addWord(w)
        }
    }

    private fun generalLiterals(deficit: Int, out: BitmapStorage, runBegin: Int, runLength: Int) {
        if (bufferUsed > buffers.size) buffers = buffers.copyOf(2 * bufferUsed)
        for (i in 0 until runLength) {
            var p = 0
            forEachLiteral { r -> buffers[p++] = r.iterator.literalWordAt(i + runBegin - r.beginOfRun()) }
            out.addWord(threshold4(deficit, buffers, bufferUsed))
        }
    }
}
