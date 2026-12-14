/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Lazy aggregation over [IteratingRlw] cursors, and the conversions between cursors and bitmaps: JavaEWAH's
 * `IteratorAggregationTest` and the aggregation half of its `IntIteratorOverIteratingRLWTest`, then fuzzed input checked
 * against the eager results.
 */
class IteratorAggregationTest {

    /** Sets of [n] bitmaps of `1 shl nbr` clustered positions each, at two densities, as JavaEWAH's tests draw them. */
    private fun collections(n: Int, nbr: Int): List<List<EwahBitmap>> {
        val cdg = ClusteredDataGenerator(123)
        return listOf(1, 4).map { sparsity ->
            val max = 1 shl (nbr + sparsity)
            List(n) {
                val bitmap = EwahBitmap()
                for (x in cdg.generateClustered(1 shl nbr, max)) bitmap.set(x)
                bitmap
            }
        }
    }

    private fun maxSizeInBits(bitmaps: List<EwahBitmap>): Int = bitmaps.maxOf { it.sizeInBits }

    private fun cursors(bitmaps: List<EwahBitmap>): List<IteratingRlw> = bitmaps.map { it.iteratingRlw() }

    @Test
    fun testAnd() {
        for (n in 1 until 10) {
            for (x in collections(n, 3)) {
                val tanswer = EwahBitmap.and(x)
                val x1 = IteratingRlw.and(cursors(x)).toEwahBitmap()
                x1.setSizeInBits(maxSizeInBits(x), false)
                x1.setSizeInBitsWithinLastWord(maxSizeInBits(x))
                assertEquals(tanswer, x1)
            }
        }
    }

    @Test
    fun testOr() {
        for (n in 1 until 10) {
            for (x in collections(n, 3)) {
                assertEquals(EwahBitmap.or(x), IteratingRlw.or(cursors(x)).toEwahBitmap())
            }
        }
    }

    // JavaEWAH repeats this eight times over an outer loop whose variable it never uses; once here.
    @Test
    fun testWideOr() {
        for (n in 100 until 1000 step 100) {
            for (x in collections(n, 3)) {
                val tanswer = EwahBitmap.or(x)
                val container = EwahBitmap()
                FastAggregation.orToContainer(container.storage, x)
                assertEquals(tanswer, container)
                assertEquals(tanswer, IteratingRlw.or(cursors(x)).toEwahBitmap())
            }
        }
    }

    @Test
    fun testXor() {
        for (x in collections(2, 3)) {
            val tanswer = x[0] xor x[1]
            assertEquals(tanswer, IteratingRlw.xor(x[0].iteratingRlw(), x[1].iteratingRlw()).toEwahBitmap())
        }
    }

    @Test
    fun testMat() {
        val b = ewahBitmapOf(0, 3)
        var n = b.iteratingRlw().toEwahBitmap()
        assertEquals(64, n.sizeInBits)
        n.setSizeInBitsWithinLastWord(b.sizeInBits)
        assertEquals(b.sizeInBits, n.sizeInBits)
        assertEquals(b, n)
        var neg = b.iteratingRlw().inv().toEwahBitmap()
        neg.setSizeInBitsWithinLastWord(b.sizeInBits)
        assertEquals(b.inv(), neg)
        for (k in 145 until 1024) b.set(k)
        n = b.iteratingRlw().toEwahBitmap()
        assertEquals(0, n.sizeInBits % 64)
        n.setSizeInBitsWithinLastWord(b.sizeInBits)
        assertEquals(b.sizeInBits, n.sizeInBits)
        assertEquals(b, n)
        neg = b.iteratingRlw().inv().toEwahBitmap()
        neg.setSizeInBitsWithinLastWord(b.sizeInBits)
        assertEquals(b.inv(), neg)
    }

    // From JavaEWAH's IntIteratorOverIteratingRLWTest.
    @Test
    fun iteratorAggregation() {
        val e1 = ewahBitmapOf(0, 2, 1000, 10001)
        val e2 = EwahBitmap()
        for (k in 64 until 450) e2.set(k)
        val e3 = EwahBitmap()
        // JavaEWAH sets these on e2, leaving e3 empty; kept as it is.
        for (k in 64 until 450) e2.set(400 * k)
        for (bufferWords in intArrayOf(IteratingRlw.DEFAULT_BUFFER_WORDS, 500)) {
            assertEquals(
                EwahBitmap.bufferedAnd(e1, e2, e3, bufferWords = 1024),
                IteratingRlw.and(e1.iteratingRlw(), e2.iteratingRlw(), e3.iteratingRlw(), bufferWords = bufferWords)
                    .toEwahBitmap(),
            )
            assertEquals(
                EwahBitmap.bufferedOr(e1, e2, e3, bufferWords = 1024),
                IteratingRlw.or(e1.iteratingRlw(), e2.iteratingRlw(), e3.iteratingRlw(), bufferWords = bufferWords)
                    .toEwahBitmap(),
            )
            assertEquals(
                EwahBitmap.bufferedXor(e1, e2, e3, bufferWords = 1024),
                IteratingRlw.xor(e1.iteratingRlw(), e2.iteratingRlw(), e3.iteratingRlw(), bufferWords = bufferWords)
                    .toEwahBitmap(),
            )
        }
    }

    // From JavaEWAH's IntIteratorOverIteratingRLWTest.
    @Test
    fun testMaterialize() {
        val e = EwahBitmap()
        for (i in 64 until 128) e.set(333 * i)
        assertEquals(e.cardinality, e.iteratingRlw().cardinality())
        val newe = EwahBitmap()
        IteratorUtil.materialize(e.iteratingRlw(), newe.storage)
        assertEquals(e, newe)
        newe.clear()
        IteratorUtil.materialize(e.iteratingRlw(), newe.storage, 4096)
        assertEquals(e, newe)
    }

    // ---------------------------------------------------------------------------------------------------------------
    // kewah's own

    @Test
    fun aCursorIsIteratedForItsSetBits() {
        val e = ewahBitmapOf(1, 64, 65, 1_000, 70_000)
        val seen = mutableListOf<Int>()
        for (bit in e.iteratingRlw()) seen += bit
        assertEquals(e.toList(), seen)
    }

    @Test
    fun noCursorsGiveAnEmptyCursor() {
        assertTrue(IteratingRlw.and(emptyList()).toEwahBitmap().isEmpty())
        assertTrue(IteratingRlw.or(emptyList()).toEwahBitmap().isEmpty())
        assertTrue(IteratingRlw.xor(emptyList()).toEwahBitmap().isEmpty())
    }

    @Test
    fun aBufferOfNoWordsFails() {
        val a = ewahBitmapOf(1)
        val b = ewahBitmapOf(2)
        assertKewahFailure { IteratingRlw.and(a.iteratingRlw(), b.iteratingRlw(), bufferWords = 0) }
        assertKewahFailure { IteratingRlw.or(a.iteratingRlw(), b.iteratingRlw(), bufferWords = 0) }
        assertKewahFailure { IteratingRlw.xor(a.iteratingRlw(), b.iteratingRlw(), bufferWords = -1) }
    }

    @Test
    fun aCopyOfALazyAggregateWalksIndependently() {
        val random = Random(77)
        val bitmaps = randomBitmaps(random, 5)
        for (make in listOf<(List<IteratingRlw>) -> IteratingRlw>(
            { IteratingRlw.and(it, bufferWords = 2) },
            { IteratingRlw.or(it, bufferWords = 2) },
            { IteratingRlw.xor(it, bufferWords = 2) },
            { IteratingRlw.or(it, bufferWords = 2).inv() },
        )) {
            val expected = make(cursors(bitmaps)).toEwahBitmap()
            val cursor = make(cursors(bitmaps))
            cursor.discardFirstWords(3)
            val copy = cursor.copy()
            val fromCursor = cursor.toEwahBitmap()
            val fromCopy = copy.toEwahBitmap()
            assertEquals(fromCursor, fromCopy)
            val skipped = expected.copy()
            assertEquals(skipped.toList().filter { it >= 3 * 64 }.map { it - 3 * 64 }, fromCopy.toList())
        }
    }

    /**
     * JavaEWAH 1.2.3 gets this wrong: with three or more cursors and a buffer shorter than a run of empty words in the
     * third, its lazy `and` consumes that run past the end of the buffer and misaligns everything after it.
     */
    @Test
    fun andOfThreeCursorsWithALongRunInTheThird() {
        fun alternating(): EwahBitmap = EwahBitmap().apply {
            for (w in 0 until 40) if (w % 2 == 0) addLiteralWord(0x5555555555555555L) else addWord(-1L)
        }
        val c0 = alternating()
        val c1 = alternating()
        val c2 = EwahBitmap().apply {
            addEmptyWords(false, 30)
            addEmptyWords(true, 10)
        }
        val expected = (c0 and c1) and c2
        assertEquals(480, expected.cardinality)
        for (bufferWords in intArrayOf(1, 2, 3, 1024)) {
            val lazy = IteratingRlw.and(c0.iteratingRlw(), c1.iteratingRlw(), c2.iteratingRlw(), bufferWords = bufferWords)
            assertEquals(expected.toList(), lazy.toEwahBitmap().toList(), "lazy, buffer of $bufferWords")
            assertEquals(expected.toList(), EwahBitmap.bufferedAnd(c0, c1, c2, bufferWords = bufferWords).toList(), "eager, buffer of $bufferWords")
        }
    }

    /**
     * JavaEWAH 1.2.3 gets this wrong: discarding words from a lazy aggregate that start in a run reads the run's length
     * after discarding it, and so discards too many. Of 13 words, discarding 5 leaves 5 there rather than 8.
     */
    @Test
    fun discardingFromALazyAggregateStartingInARun() {
        val x = EwahBitmap().apply {
            addEmptyWords(true, 3)
            repeat(10) { addLiteralWord(0x5555555555555555L) }
        }
        val y = EwahBitmap().apply { addEmptyWords(false, 13) }
        val cursor = IteratingRlw.or(x.iteratingRlw(), y.iteratingRlw(), bufferWords = 1024)
        cursor.discardFirstWords(5)
        val rest = cursor.toEwahBitmap()
        assertEquals(8 * 64, rest.sizeInBits)
        assertEquals(8 * 32, rest.cardinality)
    }

    /**
     * JavaEWAH 1.2.3 gets this wrong: after discarding a lazy aggregate's run, it skips the next running-length word too
     * when that one has no literal words, losing its run. Here that is three empty words, leaving 3 words rather than 6.
     */
    @Test
    fun discardingARunFromALazyAggregate() {
        val x = EwahBitmap().apply {
            addEmptyWords(true, 2)
            addEmptyWords(false, 3)
            addEmptyWords(true, 2)
            addLiteralWord(0x5555555555555555L)
        }
        val y = EwahBitmap().apply { addEmptyWords(false, 8) }
        val cursor = IteratingRlw.or(x.iteratingRlw(), y.iteratingRlw(), bufferWords = 1024)
        cursor.discardRunningWords()
        val rest = cursor.toEwahBitmap()
        assertEquals(6 * 64, rest.sizeInBits)
        assertEquals(listOf(3 * 64 until 5 * 64, 5 * 64 until 6 * 64 step 2).flatten(), rest.toList())
    }

    /** Lazy aggregation gives what eager aggregation gives, for every buffer size, and nests. */
    @Test
    fun fuzzedLazyAggregationEqualsEager() {
        val random = Random(20261120)
        repeat(150) { round ->
            val bitmaps = randomBitmaps(random, 1 + round % 12)
            val bufferWords = intArrayOf(1, 2, 3, 64, IteratingRlw.DEFAULT_BUFFER_WORDS)[round % 5]

            val and = EwahBitmap.and(bitmaps)
            val or = EwahBitmap.or(bitmaps)
            val xor = EwahBitmap.xor(bitmaps)
            assertEquals(and.toList(), IteratingRlw.and(cursors(bitmaps), bufferWords).toEwahBitmap().toList(), "and $round")
            assertEquals(or.toList(), IteratingRlw.or(cursors(bitmaps), bufferWords).toEwahBitmap().toList(), "or $round")
            assertEquals(xor.toList(), IteratingRlw.xor(cursors(bitmaps), bufferWords).toEwahBitmap().toList(), "xor $round")
            assertEquals(or.cardinality, IteratingRlw.or(cursors(bitmaps), bufferWords).cardinality(), "or count $round")
            assertEquals(xor.toList(), IteratingRlw.xor(cursors(bitmaps), bufferWords).asList(), "xor bits $round")

            // A lazy aggregate is a cursor, so aggregates nest: (a or b) and c, computed without materialising.
            if (bitmaps.size >= 3) {
                val nested = IteratingRlw.and(
                    IteratingRlw.or(bitmaps[0].iteratingRlw(), bitmaps[1].iteratingRlw(), bufferWords = bufferWords),
                    bitmaps[2].iteratingRlw(),
                    bufferWords = bufferWords,
                )
                assertEquals(((bitmaps[0] or bitmaps[1]) and bitmaps[2]).toList(), nested.toEwahBitmap().toList(), "nested $round")
            }
        }
    }

    private fun IteratingRlw.asList(): List<Int> {
        val out = ArrayList<Int>()
        for (bit in this) out += bit
        return out
    }
}
