/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

/**
 * A compressed bitmap in the EWAH format (Enhanced Word-Aligned Hybrid), with 64-bit words.
 *
 * Runs of words that are all zeros or all ones are stored as a count; other words are stored as they are. That makes
 * sparse and clustered bitmaps small, and lets [and], [or], [xor] and [andNot] work on the compressed form directly.
 *
 * **Building.** Bits can be set and cleared in any order, but increasing order is the fast path: setting a bit beyond
 * the last one appends in constant time, while setting one below it rewrites the bitmap in time proportional to its
 * compressed size. [addWord], [addLiteralWord] and [addEmptyWords] append whole words, which is faster still.
 *
 * **Combining.** The binary operations return a new bitmap and leave both operands as they were. The result's
 * [sizeInBits] is the larger of the two. Many bitmaps are combined at once by the functions on the companion,
 * [EwahBitmap.and], [EwahBitmap.or], [EwahBitmap.xor] and [EwahBitmap.threshold], which follow the same rules; the
 * lazy equivalents over [IteratingRlw] cursors are on its companion.
 *
 * **Serialising.** [serialize] writes JavaEWAH's format, which git's `.bitmap` files also use: big-endian, a 32-bit
 * size in bits, a 32-bit word count, the 64-bit words, then the 32-bit position of the last running-length word.
 *
 * Bit positions run from `0` to `Int.MAX_VALUE - 64`. A bitmap is not safe to change from several threads at once.
 */
public class EwahBitmap private constructor(
    internal val buffer: Buffer,
) : Iterable<Int> {

    /** The running-length word that new words are counted against: always the last one in [buffer]. */
    private var rlw: RunningLengthWord = RunningLengthWord(buffer, 0)

    /**
     * The number of bits the bitmap spans: one more than the highest bit it has been extended to, set or not.
     *
     * Bits at or beyond it read as unset.
     */
    public var sizeInBits: Int = 0
        private set

    /**
     * An empty bitmap, with room for [initialCapacityInWords] words before it grows. The capacity is only a hint.
     */
    public constructor(initialCapacityInWords: Int = LongArrayBuffer.DEFAULT_BUFFER_SIZE) :
        this(LongArrayBuffer(initialCapacityInWords))

    /** This bitmap as a [BitmapStorage], the destination the operations write their results into. */
    internal val storage: BitmapStorage = object : BitmapStorage {
        override fun addWord(newData: Long) = this@EwahBitmap.addWord(newData)

        override fun addLiteralWord(newData: Long) = this@EwahBitmap.addLiteralWord(newData)

        override fun addStreamOfLiteralWords(buffer: Buffer, start: Int, number: Int) =
            this@EwahBitmap.addStreamOfLiteralWords(buffer, start, number)

        override fun addStreamOfEmptyWords(v: Boolean, number: Long) = this@EwahBitmap.addEmptyWords(v, number)

        override fun addStreamOfNegatedLiteralWords(buffer: Buffer, start: Int, number: Int) =
            this@EwahBitmap.addStreamOfNegatedLiteralWords(buffer, start, number)

        override fun clear() = this@EwahBitmap.clear()

        override fun setSizeInBitsWithinLastWord(size: Int) = this@EwahBitmap.setSizeInBitsWithinLastWord(size)
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Building

    /**
     * Appends a word, of which the lowest [bitsThatMatter] bits count towards [sizeInBits].
     *
     * A word of all zeros or all ones extends the current run; any other is stored as a literal word.
     */
    public fun addWord(word: Long, bitsThatMatter: Int = WORD_IN_BITS) {
        sizeInBits += bitsThatMatter
        when (word) {
            0L -> insertEmptyWord(false)
            0L.inv() -> insertEmptyWord(true)
            else -> insertLiteralWord(word)
        }
    }

    /** Appends [word] as a literal word, without checking whether it could be part of a run. */
    public fun addLiteralWord(word: Long) {
        sizeInBits += WORD_IN_BITS
        insertLiteralWord(word)
    }

    /** Appends [count] words that are all ones when [value] is `true`, or all zeros when it is `false`. */
    public fun addEmptyWords(value: Boolean, count: Long) {
        if (count == 0L) return
        sizeInBits += (count * WORD_IN_BITS).toInt()
        fastAddStreamOfEmptyWords(value, count)
    }

    /**
     * Sets [bit]. A bit beyond the last is appended in constant time; one below it rewrites the bitmap.
     *
     * @throws KewahException when [bit] is negative or greater than `Int.MAX_VALUE - 64`.
     */
    @Throws(KewahException::class)
    public fun set(bit: Int) {
        set(bit, true)
    }

    /**
     * Clears [bit]. Clearing a bit beyond the last extends [sizeInBits] to cover it.
     *
     * @throws KewahException when [bit] is negative or greater than `Int.MAX_VALUE - 64`.
     */
    @Throws(KewahException::class)
    public fun clear(bit: Int) {
        set(bit, false)
    }

    /**
     * Sets [bit] to [value], so that `bitmap[bit] = value` reads naturally.
     *
     * @throws KewahException when [bit] is negative or greater than `Int.MAX_VALUE - 64`.
     */
    @Throws(KewahException::class)
    public operator fun set(bit: Int, value: Boolean) {
        if (bit > MAX_BIT || bit < 0) {
            throw KewahException("Bit position $bit is outside 0..$MAX_BIT")
        }
        if (bit < sizeInBits) {
            locateAndSet(bit, value)
        } else {
            extendAndSet(bit, value)
        }
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Reading

    /** Whether [bit] is set. A bit outside `0 until sizeInBits` is not. */
    public operator fun get(bit: Int): Boolean {
        if (bit < 0 || bit >= sizeInBits) return false
        var wordChecked = 0
        val j = iteratingRlw()
        val wordi = bit / WORD_IN_BITS
        while (wordChecked <= wordi) {
            wordChecked += j.runningLength.toInt()
            if (wordi < wordChecked) return j.runningBit
            if (wordi < wordChecked + j.numberOfLiteralWords) {
                val w = j.literalWordAt(wordi - wordChecked)
                return (w and (1L shl bit)) != 0L
            }
            wordChecked += j.numberOfLiteralWords
            j.next()
        }
        return false
    }

    /** Whether [bit] is set, so that `bit in bitmap` reads naturally. */
    public operator fun contains(bit: Int): Boolean = get(bit)

    /** The number of set bits. Computed from the compressed words each time it is read. */
    public val cardinality: Int
        get() {
            var counter = 0
            val i = ewahIterator()
            while (i.hasNext()) {
                val localRlw = i.next()
                if (localRlw.runningBit) counter += (WORD_IN_BITS * localRlw.runningLength).toInt()
                val numberOfLiteralWords = localRlw.numberOfLiteralWords
                val literalWords = i.literalWords()
                for (j in 0 until numberOfLiteralWords) {
                    counter += i.buffer().getWord(literalWords + j).countOneBits()
                }
            }
            return counter
        }

    /** The memory the compressed words take, in bytes. */
    public val sizeInBytes: Int
        get() = buffer.sizeInWords() * (WORD_IN_BITS / 8)

    /** The number of bytes [serialize] writes: [sizeInBytes] plus three 32-bit fields. */
    public val serializedSizeInBytes: Int
        get() = sizeInBytes + 3 * 4

    /** The lowest set bit, or `-1` when no bit is set. */
    public val firstSetBit: Int
        get() {
            var nword = 0
            val siw = buffer.sizeInWords()
            var pos = 0
            while (pos < siw) {
                val rl = RunningLengthWord.getRunningLength(buffer, pos)
                val rb = RunningLengthWord.getRunningBit(buffer, pos)
                if (rl > 0 && rb) return nword * WORD_IN_BITS
                nword += rl.toInt()
                val lw = RunningLengthWord.getNumberOfLiteralWords(buffer, pos).toLong()
                var p = pos + 1
                while (p <= pos + lw) {
                    val word = buffer.getWord(p)
                    if (word != 0L) {
                        val t = word and -word
                        return nword * WORD_IN_BITS + (t - 1).countOneBits()
                    }
                    nword++
                    p++
                }
                pos++
            }
            return -1
        }

    /** Whether no bit is set. */
    public fun isEmpty(): Boolean = firstSetBit < 0

    /** The set bits in ascending order. [IntIterator.nextInt] does not box. */
    override fun iterator(): IntIterator = SetBitIterator(ewahIterator())

    /** The set bits in descending order. */
    public fun reverseIterator(): IntIterator = ReverseSetBitIterator(ReverseEwahIterator(buffer), sizeInBits)

    /** The unset bits below [sizeInBits], in ascending order. */
    public fun unsetIterator(): IntIterator = UnsetBitIterator(ewahIterator(), sizeInBits)

    /** The bitmap as runs of equal bits, up to [sizeInBits]. */
    public fun chunkIterator(): ChunkIterator = ChunkIteratorImpl(ewahIterator(), sizeInBits)

    /** A cursor over the compressed words, for walking the bitmap without decompressing it. */
    public fun iteratingRlw(): IteratingRlw = IteratingBufferedRunningLengthWord(this)

    /**
     * The set bits below [sizeInBits], ascending, as a list.
     *
     * A member rather than [Iterable]'s extension, because it leaves out any set bit at or beyond [sizeInBits], as
     * JavaEWAH's `toList` does. Such bits can exist when words are appended after a bitmap whose size is not a whole
     * number of words; [iterator] and [toIntArray] still report them.
     */
    public fun toList(): List<Int> {
        val v = ArrayList<Int>()
        val i = iterator()
        while (i.hasNext()) v.add(i.nextInt())
        while (v.isNotEmpty() && v[v.size - 1] >= sizeInBits) v.removeAt(v.size - 1)
        return v
    }

    /** The set bits, ascending, in a new array. */
    public fun toIntArray(): IntArray {
        val ans = IntArray(cardinality)
        var inAnsPos = 0
        var pos = 0
        val i = ewahIterator()
        while (i.hasNext()) {
            val localRlw = i.next()
            val runningLength = localRlw.runningLength
            if (localRlw.runningBit) {
                for (j in 0 until runningLength) {
                    for (c in 0 until WORD_IN_BITS) ans[inAnsPos++] = pos++
                }
            } else {
                pos = (pos + WORD_IN_BITS * runningLength).toInt()
            }
            val numberOfLiteralWords = localRlw.numberOfLiteralWords
            val literalWords = i.literalWords()
            for (j in 0 until numberOfLiteralWords) {
                var data = i.buffer().getWord(literalWords + j)
                while (data != 0L) {
                    val t = data and -data
                    ans[inAnsPos++] = (t - 1).countOneBits() + pos
                    data = data xor t
                }
                pos += WORD_IN_BITS
            }
        }
        return ans
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Combining

    /** The bits set in both this bitmap and [other], as a new bitmap. */
    public infix fun and(other: EwahBitmap): EwahBitmap {
        val container = EwahBitmap(maxOf(buffer.sizeInWords(), other.buffer.sizeInWords()))
        andToContainer(other, container.storage)
        return container
    }

    /** The bits set in either this bitmap or [other], as a new bitmap. */
    public infix fun or(other: EwahBitmap): EwahBitmap {
        val container = EwahBitmap(buffer.sizeInWords() + other.buffer.sizeInWords())
        orToContainer(other, container.storage)
        return container
    }

    /** The bits set in exactly one of this bitmap and [other], as a new bitmap. */
    public infix fun xor(other: EwahBitmap): EwahBitmap {
        val container = EwahBitmap(buffer.sizeInWords() + other.buffer.sizeInWords())
        xorToContainer(other, container.storage)
        return container
    }

    /** The bits set in this bitmap and not in [other], as a new bitmap. */
    public infix fun andNot(other: EwahBitmap): EwahBitmap {
        val container = EwahBitmap(maxOf(buffer.sizeInWords(), other.buffer.sizeInWords()))
        andNotToContainer(other, container.storage)
        return container
    }

    /** The complement within [sizeInBits], as a new bitmap: every bit below it flipped. */
    public fun inv(): EwahBitmap = copy().also { it.negateInPlace() }

    /**
     * A new bitmap with every set bit moved [bits] positions higher, and [sizeInBits] grown by [bits].
     *
     * @throws KewahException when [bits] is negative; shifting down is not supported.
     */
    @Throws(KewahException::class)
    public infix fun shl(bits: Int): EwahBitmap {
        if (bits < 0) throw KewahException("Negative shifts are not supported: $bits")
        val sz = buffer.sizeInWords()
        val newsz = if (bits > 0) sz + (bits + (WORD_IN_BITS - 1)) / WORD_IN_BITS else sz
        val answer = EwahBitmap(newsz)
        val i = iteratingRlw()
        val fullwords = bits / WORD_IN_BITS
        val shift = bits % WORD_IN_BITS
        answer.addEmptyWords(false, fullwords.toLong())
        if (shift == 0) {
            while (true) {
                val rl = i.runningLength
                if (rl > 0) answer.addEmptyWords(i.runningBit, rl)
                val x = i.numberOfLiteralWords
                for (k in 0 until x) answer.addWord(i.literalWordAt(k))
                if (!i.next()) break
            }
        } else {
            val shiftExtension = ((sizeInBits + WORD_IN_BITS - 1) % WORD_IN_BITS) + shift >= WORD_IN_BITS
            var w = 0L
            while (true) {
                val rl = i.runningLength
                if (rl > 0) {
                    if (i.runningBit) {
                        val sw = w or (-1L shl shift)
                        answer.addWord(sw)
                        w = -1L ushr (WORD_IN_BITS - shift)
                    } else {
                        answer.addWord(w)
                        w = 0
                    }
                    if (rl > 1) answer.addEmptyWords(i.runningBit, rl - 1)
                }
                val x = i.numberOfLiteralWords
                for (k in 0 until x) {
                    val neww = i.literalWordAt(k)
                    val sw = w or (neww shl shift)
                    answer.addWord(sw)
                    w = neww ushr (WORD_IN_BITS - shift)
                }
                if (!i.next()) {
                    if (shiftExtension) answer.addWord(w)
                    break
                }
            }
        }
        answer.sizeInBits = sizeInBits + bits
        return answer
    }

    /**
     * Composes this bitmap with [other], as a new bitmap: the result keeps this bitmap's unset bits, and its n-th set
     * bit takes the value of [other]'s n-th bit.
     */
    public fun compose(other: EwahBitmap): EwahBitmap {
        val container = EwahBitmap(buffer.sizeInWords())
        composeToContainer(other, container)
        return container
    }

    /** The number of bits set in both, without building the result. */
    public fun andCardinality(other: EwahBitmap): Int = BitCounter().also { andToContainer(other, it) }.count

    /** The number of bits set in either, without building the result. */
    public fun orCardinality(other: EwahBitmap): Int = BitCounter().also { orToContainer(other, it) }.count

    /** The number of bits set in exactly one, without building the result. */
    public fun xorCardinality(other: EwahBitmap): Int = BitCounter().also { xorToContainer(other, it) }.count

    /** The number of bits set in this bitmap and not in [other], without building the result. */
    public fun andNotCardinality(other: EwahBitmap): Int = BitCounter().also { andNotToContainer(other, it) }.count

    internal fun andToContainer(a: EwahBitmap, container: BitmapStorage) {
        container.clear()
        val rlwi = IteratingBufferedRunningLengthWord(a.ewahIterator())
        val rlwj = IteratingBufferedRunningLengthWord(ewahIterator())
        while (rlwi.size > 0 && rlwj.size > 0) {
            while (rlwi.runningLength > 0 || rlwj.runningLength > 0) {
                val iIsPrey = rlwi.runningLength < rlwj.runningLength
                val prey = if (iIsPrey) rlwi else rlwj
                val predator = if (iIsPrey) rlwj else rlwi
                if (!predator.runningBit) {
                    container.addStreamOfEmptyWords(false, predator.runningLength)
                    prey.discardFirstWords(predator.runningLength)
                } else {
                    val index = prey.discharge(container, predator.runningLength)
                    container.addStreamOfEmptyWords(false, predator.runningLength - index)
                }
                predator.discardRunningWords()
            }
            val nbreLiteral = minOf(rlwi.numberOfLiteralWords, rlwj.numberOfLiteralWords)
            if (nbreLiteral > 0) {
                for (k in 0 until nbreLiteral) {
                    container.addWord(rlwi.literalWordAt(k) and rlwj.literalWordAt(k))
                }
                rlwi.discardLiteralWords(nbreLiteral.toLong())
                rlwj.discardLiteralWords(nbreLiteral.toLong())
            }
        }
        if (ADJUST_CONTAINER_SIZE_WHEN_AGGREGATING) {
            container.setSizeInBitsWithinLastWord(maxOf(sizeInBits, a.sizeInBits))
        }
    }

    internal fun andNotToContainer(a: EwahBitmap, container: BitmapStorage) {
        container.clear()
        val rlwi = IteratingBufferedRunningLengthWord(ewahIterator())
        val rlwj = IteratingBufferedRunningLengthWord(a.ewahIterator())
        while (rlwi.size > 0 && rlwj.size > 0) {
            while (rlwi.runningLength > 0 || rlwj.runningLength > 0) {
                val iIsPrey = rlwi.runningLength < rlwj.runningLength
                val prey = if (iIsPrey) rlwi else rlwj
                val predator = if (iIsPrey) rlwj else rlwi
                if ((predator.runningBit && iIsPrey) || (!predator.runningBit && !iIsPrey)) {
                    container.addStreamOfEmptyWords(false, predator.runningLength)
                    prey.discardFirstWords(predator.runningLength)
                } else if (iIsPrey) {
                    val index = prey.discharge(container, predator.runningLength)
                    container.addStreamOfEmptyWords(false, predator.runningLength - index)
                } else {
                    val index = prey.dischargeNegated(container, predator.runningLength)
                    container.addStreamOfEmptyWords(true, predator.runningLength - index)
                }
                predator.discardRunningWords()
            }
            val nbreLiteral = minOf(rlwi.numberOfLiteralWords, rlwj.numberOfLiteralWords)
            if (nbreLiteral > 0) {
                for (k in 0 until nbreLiteral) {
                    container.addWord(rlwi.literalWordAt(k) and rlwj.literalWordAt(k).inv())
                }
                rlwi.discardLiteralWords(nbreLiteral.toLong())
                rlwj.discardLiteralWords(nbreLiteral.toLong())
            }
        }
        if (rlwi.size > 0) rlwi.discharge(container)
        if (ADJUST_CONTAINER_SIZE_WHEN_AGGREGATING) {
            container.setSizeInBitsWithinLastWord(maxOf(sizeInBits, a.sizeInBits))
        }
    }

    internal fun orToContainer(a: EwahBitmap, container: BitmapStorage) {
        container.clear()
        val rlwi = IteratingBufferedRunningLengthWord(a.ewahIterator())
        val rlwj = IteratingBufferedRunningLengthWord(ewahIterator())
        while (rlwi.size > 0 && rlwj.size > 0) {
            while (rlwi.runningLength > 0 || rlwj.runningLength > 0) {
                val iIsPrey = rlwi.runningLength < rlwj.runningLength
                val prey = if (iIsPrey) rlwi else rlwj
                val predator = if (iIsPrey) rlwj else rlwi
                if (predator.runningBit) {
                    container.addStreamOfEmptyWords(true, predator.runningLength)
                    prey.discardFirstWords(predator.runningLength)
                } else {
                    val index = prey.discharge(container, predator.runningLength)
                    container.addStreamOfEmptyWords(false, predator.runningLength - index)
                }
                predator.discardRunningWords()
            }
            val nbreLiteral = minOf(rlwi.numberOfLiteralWords, rlwj.numberOfLiteralWords)
            if (nbreLiteral > 0) {
                for (k in 0 until nbreLiteral) {
                    container.addWord(rlwi.literalWordAt(k) or rlwj.literalWordAt(k))
                }
                rlwi.discardLiteralWords(nbreLiteral.toLong())
                rlwj.discardLiteralWords(nbreLiteral.toLong())
            }
        }
        val remaining = if (rlwi.size > 0) rlwi else rlwj
        remaining.discharge(container)
        container.setSizeInBitsWithinLastWord(maxOf(sizeInBits, a.sizeInBits))
    }

    internal fun xorToContainer(a: EwahBitmap, container: BitmapStorage) {
        container.clear()
        val rlwi = IteratingBufferedRunningLengthWord(a.ewahIterator())
        val rlwj = IteratingBufferedRunningLengthWord(ewahIterator())
        while (rlwi.size > 0 && rlwj.size > 0) {
            while (rlwi.runningLength > 0 || rlwj.runningLength > 0) {
                val iIsPrey = rlwi.runningLength < rlwj.runningLength
                val prey = if (iIsPrey) rlwi else rlwj
                val predator = if (iIsPrey) rlwj else rlwi
                val index = if (!predator.runningBit) {
                    prey.discharge(container, predator.runningLength)
                } else {
                    prey.dischargeNegated(container, predator.runningLength)
                }
                container.addStreamOfEmptyWords(predator.runningBit, predator.runningLength - index)
                predator.discardRunningWords()
            }
            val nbreLiteral = minOf(rlwi.numberOfLiteralWords, rlwj.numberOfLiteralWords)
            if (nbreLiteral > 0) {
                for (k in 0 until nbreLiteral) {
                    container.addWord(rlwi.literalWordAt(k) xor rlwj.literalWordAt(k))
                }
                rlwi.discardLiteralWords(nbreLiteral.toLong())
                rlwj.discardLiteralWords(nbreLiteral.toLong())
            }
        }
        val remaining = if (rlwi.size > 0) rlwi else rlwj
        remaining.discharge(container)
        container.setSizeInBitsWithinLastWord(maxOf(sizeInBits, a.sizeInBits))
    }

    internal fun composeToContainer(a: EwahBitmap, container: EwahBitmap) {
        container.clear()
        val iterator = chunkIterator()
        val aIterator = a.chunkIterator()
        var index = 0
        while (iterator.hasNext() && aIterator.hasNext()) {
            if (!iterator.nextBit()) {
                val length = iterator.nextLength()
                index += length
                container.setSizeInBits(index, false)
                iterator.move(length)
            } else {
                val length = minOf(iterator.nextLength(), aIterator.nextLength())
                index += length
                container.setSizeInBits(index, aIterator.nextBit())
                iterator.move(length)
                aIterator.move(length)
            }
        }
        container.setSizeInBits(sizeInBits, false)
    }

    /** Whether this bitmap and [other] share a set bit, stopping at the first one found. */
    public infix fun intersects(other: EwahBitmap): Boolean {
        try {
            andToContainer(other, NonEmptyVirtualStorage())
        } catch (e: NonEmptyVirtualStorage.NonEmptyException) {
            return true
        }
        return false
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Housekeeping

    /** An independent copy: changing either afterwards does not change the other. */
    public fun copy(): EwahBitmap {
        val clone = EwahBitmap(buffer.copy())
        clone.sizeInBits = sizeInBits
        clone.rlw = RunningLengthWord(clone.buffer, rlw.position)
        return clone
    }

    /** Empties the bitmap: no bits, and a [sizeInBits] of zero. Its memory is kept for reuse. */
    public fun clear() {
        sizeInBits = 0
        buffer.clear()
        rlw.position = 0
    }

    /** Releases the memory held beyond the words in use. */
    public fun trim() {
        buffer.trim()
    }

    /**
     * Grows [sizeInBits] to [size], filling the new bits with [defaultValue]. Returns `false`, changing nothing, when
     * [size] is not larger than the current size.
     *
     * @throws KewahException when [size] is larger than a bitmap can hold, `Int.MAX_VALUE - 63`.
     */
    @Throws(KewahException::class)
    public fun setSizeInBits(size: Int, defaultValue: Boolean): Boolean {
        if (size <= sizeInBits) return false
        if (size > MAX_BIT + 1) throw KewahException("Size in bits $size is larger than ${MAX_BIT + 1}")
        if (sizeInBits % WORD_IN_BITS != 0) {
            if (!defaultValue) {
                if (rlw.numberOfLiteralWords > 0) {
                    val bitsToAdd = size - sizeInBits
                    val usedBitsInLast = sizeInBits % WORD_IN_BITS
                    val freeBitsInLast = WORD_IN_BITS - usedBitsInLast
                    if (buffer.getLastWord() == 0L) {
                        rlw.setNumberOfLiteralWords((rlw.numberOfLiteralWords - 1).toLong())
                        buffer.removeLastWord()
                        sizeInBits -= usedBitsInLast
                    } else if (usedBitsInLast > 0) {
                        sizeInBits += minOf(bitsToAdd, freeBitsInLast)
                    }
                }
            } else {
                if (rlw.numberOfLiteralWords == 0) {
                    rlw.setRunningLength(rlw.runningLength - 1)
                    insertLiteralWord(0)
                }
                val maskWidth = minOf(WORD_IN_BITS - sizeInBits % WORD_IN_BITS, size - sizeInBits)
                val maskShift = sizeInBits % WORD_IN_BITS
                val mask = (0L.inv() ushr (WORD_IN_BITS - maskWidth)) shl maskShift
                buffer.orLastWord(mask)
                if (buffer.getLastWord() == 0L.inv()) {
                    buffer.removeLastWord()
                    rlw.setNumberOfLiteralWords((rlw.numberOfLiteralWords - 1).toLong())
                    insertEmptyWord(true)
                }
                sizeInBits += maskWidth
            }
        }
        addEmptyWords(defaultValue, ((size / WORD_IN_BITS) - (sizeInBits / WORD_IN_BITS)).toLong())
        if (sizeInBits < size) {
            val dist = distanceInWords(size - 1)
            if (dist > 0) insertLiteralWord(0)
            if (defaultValue) {
                val maskWidth = size - sizeInBits
                val maskShift = sizeInBits % WORD_IN_BITS
                val mask = (0L.inv() ushr (WORD_IN_BITS - maskWidth)) shl maskShift
                buffer.orLastWord(mask)
            }
            sizeInBits = size
        }
        return true
    }

    /** This bitmap with [sizeInBits] set to [size], which must lie within its last word or beyond it. */
    internal fun spanning(size: Int): EwahBitmap {
        if (sizeInBits != size) setSizeInBitsWithinLastWord(size)
        return this
    }

    /** Exchanges this bitmap's contents with [other]'s. Not `swap`, which the JavaEWAH-name layer offers. */
    internal fun exchangeWith(other: EwahBitmap) {
        buffer.swap(other.buffer)
        val tmp2 = rlw.position
        rlw.position = other.rlw.position
        other.rlw.position = tmp2
        val tmp3 = sizeInBits
        sizeInBits = other.sizeInBits
        other.sizeInBits = tmp3
    }

    /**
     * Shrinks [sizeInBits] to [size] within the last word, clearing the bits beyond it, or grows it with unset bits
     * when [size] reaches into a later word.
     */
    internal fun setSizeInBitsWithinLastWord(size: Int) {
        if ((size + WORD_IN_BITS - 1) / WORD_IN_BITS > (sizeInBits + WORD_IN_BITS - 1) / WORD_IN_BITS) {
            setSizeInBits(size, false)
            return
        }
        check((size + WORD_IN_BITS - 1) / WORD_IN_BITS == (sizeInBits + WORD_IN_BITS - 1) / WORD_IN_BITS) {
            "The size of a bitmap can only be reduced within its last word"
        }
        sizeInBits = size
        val usedBitsInLast = sizeInBits % WORD_IN_BITS
        if (usedBitsInLast == 0) return
        if (rlw.numberOfLiteralWords == 0) {
            if (rlw.runningLength > 0) {
                rlw.setRunningLength(rlw.runningLength - 1)
                val word = if (rlw.runningBit) 0L.inv() ushr (WORD_IN_BITS - usedBitsInLast) else 0L
                insertLiteralWord(word)
            }
            return
        }
        buffer.andLastWord(0L.inv() ushr (WORD_IN_BITS - usedBitsInLast))
    }

    /** Equal when both have the same set bits, whatever their compressed form or [sizeInBits]. */
    override fun equals(other: Any?): Boolean {
        if (other !is EwahBitmap) return false
        return try {
            xorToContainer(other, NonEmptyVirtualStorage())
            true
        } catch (e: NonEmptyVirtualStorage.NonEmptyException) {
            false
        }
    }

    /** A hash of the set bits, consistent with [equals]. The same value JavaEWAH computes. */
    override fun hashCode(): Int {
        var karprabin = 0
        val b = HASH_MULTIPLIER.toLong()
        val i = ewahIterator()
        while (i.hasNext()) {
            i.next()
            if (i.rlw.runningBit) {
                val rl = i.rlw.runningLength
                karprabin += (b * rl).toInt()
                karprabin += (b * (rl ushr 32)).toInt()
            }
            val nlw = i.rlw.numberOfLiteralWords
            val lw = i.literalWords()
            for (k in 0 until nlw) {
                val w = buffer.getWord(lw + k)
                karprabin += (b * w).toInt()
                karprabin += (b * (w ushr 32)).toInt()
            }
        }
        return karprabin
    }

    /** The set bits, as `{1,5,9}`. */
    override fun toString(): String {
        val answer = StringBuilder("{")
        val i = iterator()
        if (i.hasNext()) answer.append(i.nextInt())
        while (i.hasNext()) {
            answer.append(",")
            answer.append(i.nextInt())
        }
        answer.append("}")
        return answer.toString()
    }

    /** The compressed words, as JSON, for debugging. Not a stable format. */
    public fun toDebugString(): String {
        val ans = StringBuilder()
        ans.append("{\"size in bits\":")
        ans.append(sizeInBits).append(", \"size in words\":")
        ans.append(buffer.sizeInWords()).append(",")
        val i = ewahIterator()
        ans.append(" \"content\": [")
        var first = true
        while (i.hasNext()) {
            val localRlw = i.next()
            if (!first) ans.append(",")
            first = false
            ans.append("[")
            if (localRlw.runningBit) {
                ans.append(localRlw.runningLength).append(",").append(" \"1x11\", ")
            } else {
                ans.append(localRlw.runningLength).append(",").append(" \"0x00\", ")
            }
            ans.append("[")
            var j = 0
            while (j + 1 < localRlw.numberOfLiteralWords) {
                val data = i.buffer().getWord(i.literalWords() + j)
                ans.append("\"0x").append(data.toULong().toString(16)).append("\",")
                ++j
            }
            if (j < localRlw.numberOfLiteralWords) {
                val data = i.buffer().getWord(i.literalWords() + j)
                ans.append("\"0x").append(data.toULong().toString(16)).append("\"")
            }
            ans.append("]]")
        }
        ans.append("]}")
        return ans.toString()
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Serialisation

    /** The bitmap in JavaEWAH's serialised format, [serializedSizeInBytes] long. */
    public fun serialize(): ByteArray {
        val bytes = ByteArray(serializedSizeInBytes)
        writeInto(bytes, 0)
        return bytes
    }

    /**
     * Writes the bitmap in JavaEWAH's serialised format into [destination], starting at [offset]. Returns the number
     * of bytes written, [serializedSizeInBytes].
     *
     * @throws KewahException when [offset] is negative or the bytes do not fit in [destination] from there.
     */
    @Throws(KewahException::class)
    public fun serializeInto(destination: ByteArray, offset: Int = 0): Int {
        val size = serializedSizeInBytes
        if (offset < 0 || offset.toLong() + size > destination.size) {
            throw KewahException(
                "$size bytes do not fit in an array of ${destination.size} from offset $offset",
                offset,
            )
        }
        writeInto(destination, offset)
        return size
    }

    private fun writeInto(destination: ByteArray, offset: Int) {
        var p = offset
        p = writeInt(destination, p, sizeInBits)
        val siw = buffer.sizeInWords()
        p = writeInt(destination, p, siw)
        for (i in 0 until siw) p = writeLong(destination, p, buffer.getWord(i))
        writeInt(destination, p, rlw.position)
    }

    // ---------------------------------------------------------------------------------------------------------------
    // Internals

    internal fun ewahIterator(): EwahIterator = EwahIterator(buffer)

    /** Complements every bit below [sizeInBits], in place. */
    private fun negateInPlace() {
        val i = ewahIterator()
        if (!i.hasNext()) return
        while (true) {
            val rlw1 = i.next()
            rlw1.setRunningBit(!rlw1.runningBit)
            val nlw = rlw1.numberOfLiteralWords
            for (j in 0 until nlw) {
                i.buffer().negateWord(i.literalWords() + j)
            }
            if (!i.hasNext()) {
                val usedBitsInLast = sizeInBits % WORD_IN_BITS
                if (usedBitsInLast == 0) return
                if (rlw1.numberOfLiteralWords == 0) {
                    if (rlw1.runningLength > 0 && rlw1.runningBit) {
                        if (rlw1.runningLength == 1L && rlw1.position > 0) {
                            val j = ewahIterator()
                            var newRlwPos = rlw.position
                            while (j.hasNext()) {
                                val r = j.next()
                                if (r.position < rlw1.position) newRlwPos = r.position else break
                            }
                            rlw.position = newRlwPos
                            buffer.removeLastWord()
                        } else {
                            rlw1.setRunningLength(rlw1.runningLength - 1)
                        }
                        insertLiteralWord(0L.inv() ushr (WORD_IN_BITS - usedBitsInLast))
                    }
                    return
                }
                i.buffer().andWord(
                    i.literalWords() + rlw1.numberOfLiteralWords - 1,
                    0L.inv() ushr (WORD_IN_BITS - usedBitsInLast),
                )
                return
            }
        }
    }

    private fun insertEmptyWord(v: Boolean) {
        val noLiteralWords = rlw.numberOfLiteralWords == 0
        val runningLength = rlw.runningLength
        if (noLiteralWords && runningLength == 0L) rlw.setRunningBit(v)
        if (noLiteralWords && rlw.runningBit == v && runningLength < RunningLengthWord.LARGEST_RUNNING_LENGTH_COUNT) {
            rlw.setRunningLength(runningLength + 1)
            return
        }
        buffer.pushBack(0)
        rlw.position = buffer.sizeInWords() - 1
        rlw.setRunningBit(v)
        rlw.setRunningLength(1)
    }

    private fun insertLiteralWord(newData: Long) {
        val numberSoFar = rlw.numberOfLiteralWords
        if (numberSoFar >= RunningLengthWord.LARGEST_LITERAL_COUNT) {
            buffer.pushBack(0)
            rlw.position = buffer.sizeInWords() - 1
            rlw.setNumberOfLiteralWords(1)
            buffer.pushBack(newData)
        } else {
            rlw.setNumberOfLiteralWords((numberSoFar + 1).toLong())
            buffer.pushBack(newData)
        }
    }

    internal fun addStreamOfLiteralWords(buffer: Buffer, start: Int, number: Int) {
        var leftOverNumber = number
        while (leftOverNumber > 0) {
            val numberOfLiteralWords = rlw.numberOfLiteralWords
            val whatWeCanAdd = minOf(leftOverNumber, RunningLengthWord.LARGEST_LITERAL_COUNT - numberOfLiteralWords)
            rlw.setNumberOfLiteralWords((numberOfLiteralWords + whatWeCanAdd).toLong())
            leftOverNumber -= whatWeCanAdd
            this.buffer.pushBack(buffer, start, whatWeCanAdd)
            sizeInBits += whatWeCanAdd * WORD_IN_BITS
            if (leftOverNumber > 0) {
                this.buffer.pushBack(0)
                rlw.position = this.buffer.sizeInWords() - 1
            }
        }
    }

    internal fun addStreamOfNegatedLiteralWords(buffer: Buffer, start: Int, number: Int) {
        var leftOverNumber = number
        while (leftOverNumber > 0) {
            val numberOfLiteralWords = rlw.numberOfLiteralWords
            val whatWeCanAdd = minOf(leftOverNumber, RunningLengthWord.LARGEST_LITERAL_COUNT - numberOfLiteralWords)
            rlw.setNumberOfLiteralWords((numberOfLiteralWords + whatWeCanAdd).toLong())
            leftOverNumber -= whatWeCanAdd
            this.buffer.negativePushBack(buffer, start, whatWeCanAdd)
            sizeInBits += whatWeCanAdd * WORD_IN_BITS
            if (leftOverNumber > 0) {
                this.buffer.pushBack(0)
                rlw.position = this.buffer.sizeInWords() - 1
            }
        }
    }

    private fun fastAddStreamOfEmptyWords(v: Boolean, count: Long) {
        var number = count
        if (rlw.runningBit != v && rlw.size() == 0L) {
            rlw.setRunningBit(v)
        } else if (rlw.numberOfLiteralWords != 0 || rlw.runningBit != v) {
            buffer.pushBack(0)
            rlw.position = buffer.sizeInWords() - 1
            if (v) rlw.setRunningBit(true)
        }
        val runLen = rlw.runningLength
        val whatWeCanAdd = minOf(number, RunningLengthWord.LARGEST_RUNNING_LENGTH_COUNT - runLen)
        rlw.setRunningLength(runLen + whatWeCanAdd)
        number -= whatWeCanAdd
        while (number >= RunningLengthWord.LARGEST_RUNNING_LENGTH_COUNT) {
            buffer.pushBack(0)
            rlw.position = buffer.sizeInWords() - 1
            if (v) rlw.setRunningBit(true)
            rlw.setRunningLength(RunningLengthWord.LARGEST_RUNNING_LENGTH_COUNT)
            number -= RunningLengthWord.LARGEST_RUNNING_LENGTH_COUNT
        }
        if (number > 0) {
            buffer.pushBack(0)
            rlw.position = buffer.sizeInWords() - 1
            if (v) rlw.setRunningBit(true)
            rlw.setRunningLength(number)
        }
    }

    private fun extendAndSet(i: Int, value: Boolean) {
        val dist = distanceInWords(i)
        sizeInBits = i + 1
        if (value) {
            if (dist > 0) {
                if (rlw.numberOfLiteralWords > 0 && buffer.getLastWord() == 0L) {
                    buffer.removeLastWord()
                    rlw.setNumberOfLiteralWords((rlw.numberOfLiteralWords - 1).toLong())
                    insertEmptyWord(false)
                }
                if (dist > 1) fastAddStreamOfEmptyWords(false, (dist - 1).toLong())
                insertLiteralWord(1L shl (i % WORD_IN_BITS))
                return
            }
            if (rlw.numberOfLiteralWords == 0) {
                rlw.setRunningLength(rlw.runningLength - 1)
                insertLiteralWord(1L shl (i % WORD_IN_BITS))
                return
            }
            buffer.orLastWord(1L shl (i % WORD_IN_BITS))
            if (buffer.getLastWord() == 0L.inv()) {
                buffer.removeLastWord()
                rlw.setNumberOfLiteralWords((rlw.numberOfLiteralWords - 1).toLong())
                insertEmptyWord(true)
            }
        } else {
            if (dist > 0) fastAddStreamOfEmptyWords(false, dist.toLong())
        }
    }

    private fun locateAndSet(i: Int, value: Boolean) {
        var nbits = 0
        val siw = buffer.sizeInWords()
        var pos = 0
        while (pos < siw) {
            val rl = RunningLengthWord.getRunningLength(buffer, pos)
            val rb = RunningLengthWord.getRunningBit(buffer, pos)
            val lw = RunningLengthWord.getNumberOfLiteralWords(buffer, pos).toLong()
            val rbits = rl * WORD_IN_BITS
            if (i < nbits + rbits) {
                setInRunningLength(value, i, nbits, pos, rl, rb, lw)
                return
            }
            nbits += rbits.toInt()
            val lbits = lw * WORD_IN_BITS
            if (i < nbits + lbits) {
                setInLiteralWords(value, i, nbits, pos, rl, rb, lw)
                return
            }
            nbits += lbits.toInt()
            pos += (lw + 1).toInt()
        }
    }

    private fun setInRunningLength(value: Boolean, i: Int, nbits: Int, pos: Int, rl: Long, rb: Boolean, lw: Long) {
        if (value != rb) {
            val wordPosition = (i - nbits) / WORD_IN_BITS + 1
            val addedWords = if (wordPosition.toLong() == rl) 1 else 2
            buffer.expand(pos + 1, addedWords)
            val mask = 1L shl (i % WORD_IN_BITS)
            buffer.setWord(pos + 1, if (value) mask else mask.inv())
            if (rlw.position >= pos + 1) rlw.position += addedWords
            if (addedWords == 1) {
                setRlwInfo(pos, rb, rl - 1, lw + 1)
            } else {
                setRlwInfo(pos, rb, (wordPosition - 1).toLong(), 1L)
                setRlwInfo(pos + 2, rb, rl - wordPosition, lw)
                if (rlw.position == pos) rlw.position += 2
            }
        }
    }

    private fun setInLiteralWords(value: Boolean, i: Int, nbits: Int, pos: Int, rl: Long, rb: Boolean, lw: Long) {
        val wordPosition = (i - nbits) / WORD_IN_BITS + 1
        val mask = 1L shl (i % WORD_IN_BITS)
        if (value) buffer.orWord(pos + wordPosition, mask) else buffer.andWord(pos + wordPosition, mask.inv())
        val emptyWord = if (value) 0L.inv() else 0L
        if (buffer.getWord(pos + wordPosition) == emptyWord) {
            val canMergeInCurrentRlw = (value == rb || rl == 0L) && wordPosition == 1
            val canMergeInNextRlw = mergeLiteralWordInNextRunningLength(value, lw, pos, wordPosition)
            if (canMergeInCurrentRlw && canMergeInNextRlw) {
                val nextRl = RunningLengthWord.getRunningLength(buffer, pos + 2)
                val nextLw = RunningLengthWord.getNumberOfLiteralWords(buffer, pos + 2).toLong()
                buffer.collapse(pos, 2)
                setRlwInfo(pos, value, rl + 1 + nextRl, nextLw)
                if (rlw.position >= pos + 2) rlw.position -= 2
            } else if (canMergeInCurrentRlw) {
                buffer.collapse(pos + 1, 1)
                setRlwInfo(pos, value, rl + 1, lw - 1)
                if (rlw.position >= pos + 2) rlw.position--
            } else if (canMergeInNextRlw) {
                val nextRlwPos = (pos + lw + 1).toInt()
                val nextRl = RunningLengthWord.getRunningLength(buffer, nextRlwPos)
                val nextLw = RunningLengthWord.getNumberOfLiteralWords(buffer, nextRlwPos).toLong()
                buffer.collapse(pos + wordPosition, 1)
                setRlwInfo(pos, rb, rl, lw - 1)
                setRlwInfo(pos + wordPosition, value, nextRl + 1, nextLw)
                if (rlw.position >= nextRlwPos) rlw.position = (rlw.position - (lw + 1 - wordPosition)).toInt()
            } else {
                setRlwInfo(pos, rb, rl, (wordPosition - 1).toLong())
                setRlwInfo(pos + wordPosition, value, 1L, lw - wordPosition)
                if (rlw.position == pos) rlw.position += wordPosition
            }
        }
    }

    private fun mergeLiteralWordInNextRunningLength(value: Boolean, lw: Long, pos: Int, wordPosition: Int): Boolean {
        val nextRlwPos = (pos + lw + 1).toInt()
        if (lw == wordPosition.toLong() && nextRlwPos < buffer.sizeInWords()) {
            val nextRl = RunningLengthWord.getRunningLength(buffer, nextRlwPos)
            val nextRb = RunningLengthWord.getRunningBit(buffer, nextRlwPos)
            return value == nextRb || nextRl == 0L
        }
        return false
    }

    private fun setRlwInfo(pos: Int, rb: Boolean, rl: Long, lw: Long) {
        RunningLengthWord.setRunningBit(buffer, pos, rb)
        RunningLengthWord.setRunningLength(buffer, pos, rl)
        RunningLengthWord.setNumberOfLiteralWords(buffer, pos, lw)
    }

    private fun distanceInWords(i: Int): Int =
        (i + WORD_IN_BITS) / WORD_IN_BITS - (sizeInBits + WORD_IN_BITS - 1) / WORD_IN_BITS

    /** A bitmap read by [deserialize], with the number of bytes it took from the source. */
    public data class Deserialized(
        /** The bitmap read. */
        val bitmap: EwahBitmap,
        /** How many bytes it occupied in the source, from the offset reading started at. */
        val bytesRead: Int,
    )

    public companion object {
        /** The number of bits in one of a bitmap's words. */
        public const val WORD_IN_BITS: Int = 64

        /** The highest bit position a bitmap can hold. */
        private const val MAX_BIT: Int = Int.MAX_VALUE - WORD_IN_BITS

        /** JavaEWAH's hash multiplier, the golden-ratio constant, as a 32-bit integer. */
        private val HASH_MULTIPLIER: Int = 0x9e3779b1L.toInt()

        /** Whether the binary operations size their results to the larger operand. Always, as in JavaEWAH. */
        private const val ADJUST_CONTAINER_SIZE_WHEN_AGGREGATING: Boolean = true

        /** The bytes of the fixed fields: size in bits, word count and running-length word position. */
        private const val HEADER_BYTES: Int = 8
        private const val TRAILER_BYTES: Int = 4

        // -----------------------------------------------------------------------------------------------------------
        // Aggregating many bitmaps
        //
        // Every function here returns a new bitmap and leaves its inputs as they were, as the binary operations do. With
        // no bitmaps the result is empty, and with one it is a copy of it. The result's sizeInBits is the largest among
        // the inputs.

        /** The bits set in every one of [bitmaps], computed as JavaEWAH's `EWAHCompressedBitmap.and` does. */
        public fun and(vararg bitmaps: EwahBitmap): EwahBitmap = and(bitmaps.asList())

        /** The bits set in every one of [bitmaps], computed as JavaEWAH's `EWAHCompressedBitmap.and` does. */
        public fun and(bitmaps: Iterable<EwahBitmap>): EwahBitmap = aggregate(bitmaps.toList()) { FastAggregation.and(it) }

        /** The bits set in any of [bitmaps], merging the two smallest first. */
        public fun or(vararg bitmaps: EwahBitmap): EwahBitmap = or(bitmaps.asList())

        /** The bits set in any of [bitmaps], merging the two smallest first. */
        public fun or(bitmaps: Iterable<EwahBitmap>): EwahBitmap = aggregate(bitmaps.toList()) { FastAggregation.or(it) }

        /** The bits set in an odd number of [bitmaps], merging the two smallest first. */
        public fun xor(vararg bitmaps: EwahBitmap): EwahBitmap = xor(bitmaps.asList())

        /** The bits set in an odd number of [bitmaps], merging the two smallest first. */
        public fun xor(bitmaps: Iterable<EwahBitmap>): EwahBitmap = aggregate(bitmaps.toList()) { FastAggregation.xor(it) }

        /** The number of bits set in every one of [bitmaps], without building the result. */
        public fun andCardinality(vararg bitmaps: EwahBitmap): Int = andCardinality(bitmaps.asList())

        /** The number of bits set in every one of [bitmaps], without building the result. */
        public fun andCardinality(bitmaps: Iterable<EwahBitmap>): Int =
            count(bitmaps.toList()) { counter, many -> FastAggregation.andToContainer(counter, many) }

        /** The number of bits set in any of [bitmaps], without building the result. */
        public fun orCardinality(vararg bitmaps: EwahBitmap): Int = orCardinality(bitmaps.asList())

        /** The number of bits set in any of [bitmaps], without building the result. */
        public fun orCardinality(bitmaps: Iterable<EwahBitmap>): Int =
            count(bitmaps.toList()) { counter, many -> FastAggregation.orToContainer(counter, many) }

        /**
         * The bits set in every one of [bitmaps], computed a pass at a time over an uncompressed buffer of
         * [bufferWords] words per bitmap. Faster than [and] when the bitmaps are dense; the result is the same.
         *
         * @throws KewahException when [bufferWords] is less than one.
         */
        @Throws(KewahException::class)
        public fun bufferedAnd(vararg bitmaps: EwahBitmap, bufferWords: Int = IteratingRlw.DEFAULT_BUFFER_WORDS): EwahBitmap =
            bufferedAnd(bitmaps.asList(), bufferWords)

        /**
         * The bits set in every one of [bitmaps], computed a pass at a time over an uncompressed buffer of
         * [bufferWords] words per bitmap. Faster than [and] when the bitmaps are dense; the result is the same.
         *
         * @throws KewahException when [bufferWords] is less than one.
         */
        @Throws(KewahException::class)
        public fun bufferedAnd(bitmaps: Iterable<EwahBitmap>, bufferWords: Int = IteratingRlw.DEFAULT_BUFFER_WORDS): EwahBitmap =
            buffered(bitmaps.toList(), bufferWords) { container, many ->
                FastAggregation.bufferedAndToContainer(container, bufferWords, many)
            }

        /**
         * The bits set in any of [bitmaps], computed a pass at a time over an uncompressed buffer of [bufferWords]
         * words. Faster than [or] when there are many bitmaps; the result is the same.
         *
         * @throws KewahException when [bufferWords] is less than one.
         */
        @Throws(KewahException::class)
        public fun bufferedOr(vararg bitmaps: EwahBitmap, bufferWords: Int = IteratingRlw.DEFAULT_BUFFER_WORDS): EwahBitmap =
            bufferedOr(bitmaps.asList(), bufferWords)

        /**
         * The bits set in any of [bitmaps], computed a pass at a time over an uncompressed buffer of [bufferWords]
         * words. Faster than [or] when there are many bitmaps; the result is the same.
         *
         * @throws KewahException when [bufferWords] is less than one.
         */
        @Throws(KewahException::class)
        public fun bufferedOr(bitmaps: Iterable<EwahBitmap>, bufferWords: Int = IteratingRlw.DEFAULT_BUFFER_WORDS): EwahBitmap =
            buffered(bitmaps.toList(), bufferWords) { container, many ->
                FastAggregation.bufferedOrToContainer(container, bufferWords, many)
            }

        /**
         * The bits set in an odd number of [bitmaps], computed a pass at a time over an uncompressed buffer of
         * [bufferWords] words. Faster than [xor] when there are many bitmaps; the result is the same.
         *
         * @throws KewahException when [bufferWords] is less than one.
         */
        @Throws(KewahException::class)
        public fun bufferedXor(vararg bitmaps: EwahBitmap, bufferWords: Int = IteratingRlw.DEFAULT_BUFFER_WORDS): EwahBitmap =
            bufferedXor(bitmaps.asList(), bufferWords)

        /**
         * The bits set in an odd number of [bitmaps], computed a pass at a time over an uncompressed buffer of
         * [bufferWords] words. Faster than [xor] when there are many bitmaps; the result is the same.
         *
         * @throws KewahException when [bufferWords] is less than one.
         */
        @Throws(KewahException::class)
        public fun bufferedXor(bitmaps: Iterable<EwahBitmap>, bufferWords: Int = IteratingRlw.DEFAULT_BUFFER_WORDS): EwahBitmap =
            buffered(bitmaps.toList(), bufferWords) { container, many ->
                FastAggregation.bufferedXorToContainer(container, bufferWords, many)
            }

        /**
         * The bits set in at least [minimum] of [bitmaps]: the threshold function. A [minimum] of one gives their [or],
         * and one equal to their number gives their [and]; one of zero or less sets every bit up to the largest
         * [sizeInBits].
         */
        public fun threshold(minimum: Int, vararg bitmaps: EwahBitmap): EwahBitmap = threshold(minimum, bitmaps.asList())

        /**
         * The bits set in at least [minimum] of [bitmaps]: the threshold function. A [minimum] of one gives their [or],
         * and one equal to their number gives their [and]; one of zero or less sets every bit up to the largest
         * [sizeInBits].
         */
        public fun threshold(minimum: Int, bitmaps: Iterable<EwahBitmap>): EwahBitmap {
            val many = bitmaps.toList()
            val container = EwahBitmap()
            RunningBitmapMerge.symmetric(ThresholdFuncBitmap(minimum), container.storage, many)
            return container.spanning(FastAggregation.maxSizeInBits(many))
        }

        private inline fun aggregate(bitmaps: List<EwahBitmap>, many: (List<EwahBitmap>) -> EwahBitmap): EwahBitmap =
            when (bitmaps.size) {
                0 -> EwahBitmap()
                1 -> bitmaps[0].copy()
                else -> many(bitmaps).spanning(FastAggregation.maxSizeInBits(bitmaps))
            }

        private inline fun count(bitmaps: List<EwahBitmap>, many: (BitmapStorage, List<EwahBitmap>) -> Unit): Int =
            when (bitmaps.size) {
                0 -> 0
                1 -> bitmaps[0].cardinality
                else -> BitCounter().also { many(it, bitmaps) }.count
            }

        private inline fun buffered(
            bitmaps: List<EwahBitmap>,
            bufferWords: Int,
            many: (BitmapStorage, List<EwahBitmap>) -> Unit,
        ): EwahBitmap {
            if (bufferWords < 1) throw KewahException("A buffer needs at least one word, not $bufferWords")
            return aggregate(bitmaps) { EwahBitmap().also { container -> many(container.storage, it) } }
        }

        /**
         * Reads a bitmap in JavaEWAH's serialised format from [source], starting at [offset]. The source may continue
         * after the bitmap; [Deserialized.bytesRead] says where it ended.
         *
         * @throws KewahException when the input is truncated or malformed: a negative size, a word count of zero or
         * one running past the end of [source], words whose running-length markers do not add up to the word count,
         * or a last running-length position that is not one of them. Its [KewahException.offset] is where in
         * [source] the problem was found.
         */
        @Throws(KewahException::class)
        public fun deserialize(source: ByteArray, offset: Int = 0): Deserialized {
            if (offset < 0 || offset > source.size) {
                throw KewahException("Offset $offset is outside an array of ${source.size} bytes", offset)
            }
            if (source.size - offset < HEADER_BYTES) {
                throw KewahException("Truncated: no room for the size and word count", offset)
            }
            val sizeInBits = readInt(source, offset)
            if (sizeInBits < 0) throw KewahException("Negative size in bits: $sizeInBits", offset)
            val wordCount = readInt(source, offset + 4)
            if (wordCount < 1) throw KewahException("Word count $wordCount is less than one", offset + 4)
            val total = HEADER_BYTES.toLong() + wordCount.toLong() * 8 + TRAILER_BYTES
            if (source.size - offset < total) {
                throw KewahException(
                    "Truncated: $wordCount words need $total bytes, but ${source.size - offset} remain",
                    offset + 4,
                )
            }
            val words = LongArray(wordCount)
            var p = offset + HEADER_BYTES
            for (i in 0 until wordCount) {
                words[i] = readLong(source, p)
                p += 8
            }
            val rlwPosition = readInt(source, p)
            validateMarkers(words, rlwPosition, offset, p)
            val buffer = LongArrayBuffer(words, wordCount)
            val bitmap = EwahBitmap(buffer)
            bitmap.sizeInBits = sizeInBits
            bitmap.rlw = RunningLengthWord(buffer, rlwPosition)
            return Deserialized(bitmap, total.toInt())
        }

        /**
         * Checks that the running-length markers in [words] chain exactly to their end, and that [rlwPosition] is one
         * of them, so that iterating the bitmap cannot read outside its words.
         */
        private fun validateMarkers(words: LongArray, rlwPosition: Int, offset: Int, rlwOffset: Int) {
            var pos = 0
            var rlwFound = false
            while (pos < words.size) {
                if (pos == rlwPosition) rlwFound = true
                val literals = (words[pos] ushr (1 + RunningLengthWord.RUNNING_LENGTH_BITS)).toInt()
                val next = pos.toLong() + literals + 1
                if (next > words.size) {
                    throw KewahException(
                        "Malformed: the marker at word $pos declares $literals literal words, past the last word",
                        offset + HEADER_BYTES + pos * 8,
                    )
                }
                pos = next.toInt()
            }
            if (!rlwFound) {
                throw KewahException(
                    "Malformed: running-length word position $rlwPosition is not a marker",
                    rlwOffset,
                )
            }
        }

        private fun readInt(source: ByteArray, at: Int): Int =
            ((source[at].toInt() and 0xff) shl 24) or
                ((source[at + 1].toInt() and 0xff) shl 16) or
                ((source[at + 2].toInt() and 0xff) shl 8) or
                (source[at + 3].toInt() and 0xff)

        private fun readLong(source: ByteArray, at: Int): Long =
            (readInt(source, at).toLong() shl 32) or (readInt(source, at + 4).toLong() and 0xffffffffL)

        private fun writeInt(destination: ByteArray, at: Int, value: Int): Int {
            destination[at] = (value ushr 24).toByte()
            destination[at + 1] = (value ushr 16).toByte()
            destination[at + 2] = (value ushr 8).toByte()
            destination[at + 3] = value.toByte()
            return at + 4
        }

        private fun writeLong(destination: ByteArray, at: Int, value: Long): Int {
            writeInt(destination, at, (value ushr 32).toInt())
            writeInt(destination, at + 4, value.toInt())
            return at + 8
        }
    }
}

/**
 * A bitmap with [bits] set, as `listOf` builds a list. The bits may come in any order; increasing order is fastest.
 *
 * @throws KewahException when a bit is negative or greater than `Int.MAX_VALUE - 64`.
 */
@Throws(KewahException::class)
public fun ewahBitmapOf(vararg bits: Int): EwahBitmap {
    val a = EwahBitmap()
    for (k in bits) a.set(k)
    return a
}

/**
 * Builds a bitmap by running [builder] on a new, empty one, as `buildList` builds a list.
 *
 * [builder] may throw [KewahException] from [EwahBitmap.set], which propagates.
 */
public inline fun buildEwahBitmap(builder: EwahBitmap.() -> Unit): EwahBitmap = EwahBitmap().apply(builder)
