/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

/** Walks a bitmap's running-length words in order, one marker and its literal words at a time. */
internal class EwahIterator private constructor(
    private var pointer: Int,
    val rlw: RunningLengthWord,
    private val size: Int,
) {
    constructor(buffer: Buffer) : this(0, RunningLengthWord(buffer, 0), buffer.sizeInWords())

    fun buffer(): Buffer = rlw.buffer

    /** The position in the buffer of the current running-length word's first literal word. */
    fun literalWords(): Int = pointer - rlw.numberOfLiteralWords

    fun hasNext(): Boolean = pointer < size

    fun next(): RunningLengthWord {
        rlw.position = pointer
        pointer += rlw.numberOfLiteralWords + 1
        return rlw
    }

    fun copy(): EwahIterator = EwahIterator(pointer, rlw.copy(), size)
}

/** Walks a bitmap's running-length words from the last to the first. */
internal class ReverseEwahIterator(buffer: Buffer) {
    private val positions: ArrayList<Int>
    private var pointer: Int = 0
    val rlw: RunningLengthWord = RunningLengthWord(buffer, pointer)

    init {
        positions = ArrayList(buffer.sizeInWords())
        while (pointer < buffer.sizeInWords()) {
            positions.add(pointer)
            rlw.position = pointer
            pointer += rlw.numberOfLiteralWords + 1
        }
    }

    fun buffer(): Buffer = rlw.buffer

    fun position(): Int = pointer

    fun hasPrevious(): Boolean = positions.isNotEmpty()

    fun previous(): RunningLengthWord {
        pointer = positions.removeAt(positions.size - 1)
        rlw.position = pointer
        return rlw
    }
}
