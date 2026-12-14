/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

/**
 * Eager aggregation of many bitmaps: JavaEWAH's `FastAggregation`, with the many-bitmap functions of its bitmap class.
 * The public entry points are on [EwahBitmap.Companion]; these take at least two bitmaps and write into a container.
 */
internal object FastAggregation {

    private val bySizeInBytes: Comparator<EwahBitmap> = compareBy { it.sizeInBytes }

    /** The largest [EwahBitmap.sizeInBits] among [bitmaps]. */
    fun maxSizeInBits(bitmaps: List<EwahBitmap>): Int = bitmaps.maxOfOrNull { it.sizeInBits } ?: 0

    private fun largestSizeInWords(bitmaps: List<EwahBitmap>): Int = bitmaps.maxOfOrNull { it.buffer.sizeInWords() } ?: 0

    /**
     * The `and` of [bitmaps], at least two, folded in order through two alternating bitmaps: JavaEWAH's
     * `EWAHCompressedBitmap.and(EWAHCompressedBitmap...)`.
     */
    fun and(bitmaps: List<EwahBitmap>): EwahBitmap {
        if (bitmaps.size == 2) return bitmaps[0] and bitmaps[1]
        val initialSize = largestSizeInWords(bitmaps)
        val answer = EwahBitmap(initialSize)
        val tmp = EwahBitmap(initialSize)
        bitmaps[0].andToContainer(bitmaps[1], answer.storage)
        for (k in 2 until bitmaps.size) {
            answer.andToContainer(bitmaps[k], tmp.storage)
            tmp.exchangeWith(answer)
            tmp.clear()
        }
        return answer
    }

    /** Writes the `and` of [bitmaps], at least two, into [container]: JavaEWAH's `andWithContainer`. */
    fun andToContainer(container: BitmapStorage, bitmaps: List<EwahBitmap>) {
        if (bitmaps.size == 2) {
            bitmaps[0].andToContainer(bitmaps[1], container)
            return
        }
        val initialSize = largestSizeInWords(bitmaps)
        var answer = EwahBitmap(initialSize)
        var tmp = EwahBitmap(initialSize)
        bitmaps[0].andToContainer(bitmaps[1], answer.storage)
        for (k in 2 until bitmaps.size - 1) {
            answer.andToContainer(bitmaps[k], tmp.storage)
            val tmp2 = answer
            answer = tmp
            tmp = tmp2
            tmp.clear()
        }
        answer.andToContainer(bitmaps[bitmaps.size - 1], container)
    }

    /** The `or` of [bitmaps], at least one, merging the two smallest first. */
    fun or(bitmaps: List<EwahBitmap>): EwahBitmap = mergeSmallestFirst(bitmaps) { a, b -> a or b }

    /** The `xor` of [bitmaps], at least one, merging the two smallest first. */
    fun xor(bitmaps: List<EwahBitmap>): EwahBitmap = mergeSmallestFirst(bitmaps) { a, b -> a xor b }

    private inline fun mergeSmallestFirst(bitmaps: List<EwahBitmap>, op: (EwahBitmap, EwahBitmap) -> EwahBitmap): EwahBitmap {
        val pq = PriorityQ(bitmaps.size, bySizeInBytes)
        for (b in bitmaps) pq.add(b)
        while (pq.size > 1) {
            val x1 = pq.poll()
            val x2 = pq.poll()
            pq.add(op(x1, x2))
        }
        return pq.poll()
    }

    /** Writes the `or` of [bitmaps], at least two, into [container], merging the two smallest first. */
    fun orToContainer(container: BitmapStorage, bitmaps: List<EwahBitmap>) {
        val (x1, x2) = mergeDownToTwo(bitmaps) { a, b -> a or b }
        x1.orToContainer(x2, container)
    }

    /** Writes the `xor` of [bitmaps], at least two, into [container], merging the two smallest first. */
    fun xorToContainer(container: BitmapStorage, bitmaps: List<EwahBitmap>) {
        val (x1, x2) = mergeDownToTwo(bitmaps) { a, b -> a xor b }
        x1.xorToContainer(x2, container)
    }

    private inline fun mergeDownToTwo(
        bitmaps: List<EwahBitmap>,
        op: (EwahBitmap, EwahBitmap) -> EwahBitmap,
    ): Pair<EwahBitmap, EwahBitmap> {
        val pq = PriorityQ(bitmaps.size, bySizeInBytes)
        for (b in bitmaps) pq.add(b)
        while (pq.size > 2) {
            val x1 = pq.poll()
            val x2 = pq.poll()
            pq.add(op(x1, x2))
        }
        return pq.poll() to pq.poll()
    }

    /**
     * The number of uncompressed words the buffered functions need at most, so that a large buffer size costs nothing
     * on small bitmaps. The result does not depend on the buffer size, only the number of passes does.
     */
    private fun bufferLength(bufferWords: Long, bitmaps: List<EwahBitmap>): Int {
        val longest = bitmaps.maxOf { (it.sizeInBits.toLong() + EwahBitmap.WORD_IN_BITS - 1) / EwahBitmap.WORD_IN_BITS }
        return minOf(bufferWords, longest + 1).toInt()
    }

    /** Writes the `and` of [bitmaps] into [container], [bufSize] words per bitmap per pass: `bufferedandWithContainer`. */
    fun bufferedAndToContainer(container: BitmapStorage, bufSize: Int, bitmaps: List<EwahBitmap>) {
        val al = bitmaps.mapTo(ArrayList<IteratingRlw>()) { IteratingBufferedRunningLengthWord(it) }
        val hardBitmap = LongArray(bufferLength(bufSize.toLong() * bitmaps.size, bitmaps))
        if (al.any { it.size == 0L }) al.clear()
        while (al.isNotEmpty()) {
            hardBitmap.fill(0L.inv())
            var effective = Int.MAX_VALUE
            for (i in al) {
                val eff = IteratorAggregation.inplaceAnd(hardBitmap, i)
                if (eff < effective) effective = eff
            }
            for (k in 0 until effective) container.addWord(hardBitmap[k])
            if (al.any { it.size == 0L }) al.clear()
        }
    }

    /** Writes the `or` of [bitmaps] into [container], [bufSize] words per pass: `bufferedorWithContainer`. */
    fun bufferedOrToContainer(container: BitmapStorage, bufSize: Int, bitmaps: List<EwahBitmap>) {
        bufferedOrXorToContainer(container, bufSize, bitmaps, xor = false)
    }

    /** Writes the `xor` of [bitmaps] into [container], [bufSize] words per pass: `bufferedxorWithContainer`. */
    fun bufferedXorToContainer(container: BitmapStorage, bufSize: Int, bitmaps: List<EwahBitmap>) {
        bufferedOrXorToContainer(container, bufSize, bitmaps, xor = true)
    }

    private fun bufferedOrXorToContainer(container: BitmapStorage, bufSize: Int, bitmaps: List<EwahBitmap>, xor: Boolean) {
        // Longest first: a shorter bitmap runs out first, and every one after it is then left out of the pass.
        val sbitmaps = bitmaps.sortedByDescending { it.sizeInBits }
        val range = maxSizeInBits(sbitmaps)
        val al = sbitmaps.map { IteratingBufferedRunningLengthWord(it) }
        val hardBitmap = LongArray(bufferLength(bufSize.toLong(), bitmaps))
        var maxr = al.size
        while (maxr > 0) {
            var effective = 0
            var k = 0
            while (k < maxr) {
                if (al[k].size > 0) {
                    val eff = if (xor) IteratorAggregation.inplaceXor(hardBitmap, al[k]) else IteratorAggregation.inplaceOr(hardBitmap, al[k])
                    if (eff > effective) effective = eff
                } else {
                    maxr = k
                }
                ++k
            }
            for (j in 0 until effective) container.addWord(hardBitmap[j])
            hardBitmap.fill(0L)
        }
        container.setSizeInBitsWithinLastWord(range)
    }
}
