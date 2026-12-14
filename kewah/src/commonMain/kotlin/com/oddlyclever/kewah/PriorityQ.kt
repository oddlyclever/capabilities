/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

/**
 * A binary min-heap of at most [maxSize] elements, ordered by [comparator]: JavaEWAH's `datastructure.PriorityQ`.
 * Common Kotlin has no priority queue, so the eager aggregation uses this one too, through [add].
 *
 * Elements can be [toss]ed in unordered and heaped once with [buildHeap]; the head can be changed in place and put
 * back with [percolateDown], which is what the symmetric functions do with the bitmap they have just advanced.
 */
internal class PriorityQ<T : Any>(maxSize: Int, private val comparator: Comparator<T>) {
    private val a: Array<Any?> = arrayOfNulls(maxSize + 1)
    private var lastIndex = 0

    val size: Int get() = lastIndex

    fun isEmpty(): Boolean = lastIndex == 0

    @Suppress("UNCHECKED_CAST")
    private fun at(i: Int): T = a[i] as T

    /** Adds [t] without restoring the heap order; call [buildHeap] before reading. */
    fun toss(t: T) {
        a[++lastIndex] = t
    }

    /** Adds [t] and restores the heap order. */
    fun add(t: T) {
        var i = ++lastIndex
        while (i > 1 && comparator.compare(t, at(i / 2)) < 0) {
            a[i] = a[i / 2]
            i /= 2
        }
        a[i] = t
    }

    /** The smallest element. */
    fun peek(): T = at(1)

    /** Restores the heap order over everything [toss]ed in. */
    fun buildHeap() {
        for (i in lastIndex / 2 downTo 1) percolateDown(i)
    }

    /** Restores the heap order after the head has changed. */
    fun percolateDown() {
        percolateDown(1)
    }

    private fun percolateDown(start: Int) {
        var i = start
        val ai = at(i)
        while (true) {
            val l = 2 * i
            val r = l + 1
            var smallest = i
            if (r <= lastIndex) {
                if (comparator.compare(at(l), ai) < 0) {
                    smallest = l
                    if (comparator.compare(at(r), at(smallest)) < 0) smallest = r
                } else if (comparator.compare(at(r), ai) < 0) {
                    smallest = r
                }
            } else if (l <= lastIndex && comparator.compare(at(l), ai) < 0) {
                smallest = l
            }
            if (i != smallest) {
                a[i] = a[smallest]
                i = smallest
            } else {
                a[smallest] = ai
                return
            }
        }
    }

    /** Removes and returns the smallest element. */
    fun poll(): T {
        val ans = at(1)
        a[1] = a[lastIndex]
        a[lastIndex--] = null
        if (lastIndex > 0) percolateDown(1)
        return ans
    }
}
