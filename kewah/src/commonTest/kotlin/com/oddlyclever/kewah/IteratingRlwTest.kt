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
 * JavaEWAH's tests of walking a bitmap's run-length words through [IteratingRlw]. JavaEWAH read the words through its
 * `IntIteratorOverIteratingRLW`; here [setBitsOf] reads them the same way through the public interface.
 */
class IteratingRlwTest {

    @Test
    fun testConsecClean() {
        val e = EwahBitmap()
        for (i in 64 until 128) e.set(i)
        val bits = setBitsOf(e.iteratingRlw())
        assertEquals(64, bits.size)
        assertEquals(e.toList(), bits)
    }

    @Test
    fun testConsecCleanStartOnes() {
        val e = EwahBitmap()
        for (i in 0 until 2 * 64) e.set(i)
        for (i in 4 * 64 until 5 * 64) e.set(i)
        val bits = setBitsOf(e.iteratingRlw())
        assertEquals(3 * 64, bits.size)
        assertEquals(e.toList(), bits)
    }

    @Test
    fun testStartDirty() {
        val e = EwahBitmap()
        for (i in 1 until 2 * 64) e.set(i)
        for (i in 4 * 64 until 5 * 64) e.set(i)
        val bits = setBitsOf(e.iteratingRlw())
        assertEquals(3 * 64 - 1, bits.size)
        assertEquals(e.toList(), bits)
    }

    @Test
    fun testEmpty() {
        assertTrue(setBitsOf(EwahBitmap().iteratingRlw()).isEmpty())
    }

    @Test
    fun testRandomish() {
        // JavaEWAH draws from Math.random(); a fixed seed here.
        val random = Random(100_000)
        val e = EwahBitmap()
        val upperlimit = 100000
        for (i in 0 until upperlimit) {
            val probabilityOfOne = minOf(i / (upperlimit / 2).toDouble(), 1.0)
            if (random.nextDouble() < probabilityOfOne) e.set(i)
        }
        val bits = setBitsOf(e.iteratingRlw())
        assertEquals(e.cardinality, bits.size)
        assertEquals(e.toList(), bits)
    }

    @Test
    fun copyWalksIndependently() {
        val e = ewahBitmapOf(3, 70, 100_000)
        val rlw = e.iteratingRlw()
        val copy = rlw.copy()
        assertEquals(e.toList(), setBitsOf(rlw))
        assertEquals(e.toList(), setBitsOf(copy))
    }

    @Test
    fun sizeIsTheCurrentWordsRunAndLiterals() {
        val e = EwahBitmap()
        e.addEmptyWords(false, 3)
        e.addLiteralWord(5L)
        e.addEmptyWords(true, 2)
        val rlw = e.iteratingRlw()
        var words = 0L
        do {
            assertEquals(rlw.runningLength + rlw.numberOfLiteralWords, rlw.size)
            words += rlw.size
        } while (rlw.next())
        assertEquals(6L, words)
    }
}
