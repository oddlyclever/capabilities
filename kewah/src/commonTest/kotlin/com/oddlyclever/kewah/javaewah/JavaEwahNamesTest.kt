package com.oddlyclever.kewah.javaewah

import com.oddlyclever.kewah.KewahException
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNotSame
import kotlin.test.assertTrue

/** The names that do more than rename, and that the rest reach what they are named for. */
class JavaEwahNamesTest {
    private val a = EWAHCompressedBitmap.bitmapOf(1, 2, 3, 100)
    private val b = EWAHCompressedBitmap.bitmapOf(2, 3, 4, 100)
    private val c = EWAHCompressedBitmap.bitmapOf(3, 4, 5, 100)

    private fun IntIterator.drain(): List<Int> = buildList { while (hasNext()) add(next()) }

    @Test
    fun notChangesTheBitmapItself() {
        val bitmap = EWAHCompressedBitmap.bitmapOf(0, 2, 4)
        val copy = bitmap.clone()
        bitmap.not()
        assertEquals(listOf(1, 3), bitmap.toList())
        assertEquals(5, bitmap.sizeInBits())
        assertEquals(listOf(0, 2, 4), copy.toList())
        bitmap.set(70) // Still one to build on.
        assertEquals(listOf(1, 3, 70), bitmap.toList())
    }

    @Test
    fun deserializeReplacesWhatTheBitmapHeld() {
        val bytes = ByteArray(5) + a.serialize()
        val bitmap = EWAHCompressedBitmap.bitmapOf(7, 8, 5_000)
        assertEquals(a.serializedSizeInBytes(), bitmap.deserialize(bytes, 5))
        assertEquals(a, bitmap)
        bitmap.set(200)
        assertEquals(listOf(1, 2, 3, 100, 200), bitmap.toList())
    }

    @Test
    fun malformedBytesLeaveTheBitmapAsItWas() {
        val bitmap = a.clone()
        assertFailsWith<KewahException> { bitmap.deserialize(b.serialize().copyOf(10)) }
        assertEquals(a, bitmap)
        assertFailsWith<KewahException> { a.serialize(ByteArray(4)) }
    }

    @Test
    fun swapExchangesTheTwo() {
        val x = a.clone()
        val y = c.clone()
        x.swap(y)
        assertEquals(c, x)
        assertEquals(a, y)
    }

    @Test
    fun aBitmapsNames() {
        assertEquals(4, a.cardinality())
        assertEquals(101, a.sizeInBits())
        assertEquals(a.sizeInBytes, a.sizeInBytes())
        assertEquals(a.serialize().size, a.serializedSizeInBytes())
        assertEquals(1, a.getFirstSetBit())
        assertEquals(listOf(1, 2, 3, 100), a.intIterator().drain())
        assertEquals(listOf(100, 3, 2, 1), a.reverseIntIterator().drain())
        assertEquals(listOf(0, 4), a.clearIntIterator().drain().take(2))
        assertEquals(listOf(1, 2, 3, 100), a.getPositions())
        assertContentEquals(intArrayOf(1, 2, 3, 100), a.toArray())
        assertEquals(listOf(11, 12, 13, 110), a.shift(10).toList())
        val words = EWAHCompressedBitmap()
        words.add(3)
        words.addStreamOfEmptyWords(true, 1L)
        words.add(1, 1)
        assertEquals(listOf(0, 1) + (64..127) + 128, words.toList())
        val chunks: ChunkIterator = a.chunkIterator()
        assertEquals(false, chunks.nextBit())
    }

    @Test
    fun manyBitmapsAtOnce() {
        assertEquals(listOf(3, 100), EWAHCompressedBitmap.and(a, b, c).toList())
        assertEquals(6, EWAHCompressedBitmap.orCardinality(a, b, c))
        val or = listOf(1, 2, 3, 4, 5, 100)
        val xor = listOf(1, 3, 5, 100)
        assertEquals(or, FastAggregation.or(a, b, c).toList())
        assertEquals(or, FastAggregation.or(listOf(a, b, c).iterator()).toList())
        assertEquals(or, FastAggregation.bufferedor(4, a, b, c).toList())
        assertEquals(xor, FastAggregation.xor(a, b, c).toList())
        assertEquals(xor, FastAggregation.xor(listOf(a, b, c).iterator()).toList())
        assertEquals(xor, FastAggregation.bufferedxor(4, a, b, c).toList())
        assertEquals(listOf(3, 100), FastAggregation.bufferedand(4, a, b, c).toList())
        assertNotSame(a, FastAggregation.or(a))
    }

    @Test
    fun cursors() {
        fun all(): Array<IteratingRLW> = IteratorUtil.toIterators(a, b, c)
        val or = listOf(1, 2, 3, 4, 5, 100)
        assertEquals(or, IteratorUtil.materialize(IteratorAggregation.bufferedor(*all())).toList())
        assertEquals(or, IteratorUtil.toSetBitsIntIterator(IteratorAggregation.bufferedor(4, *all())).drain())
        assertEquals(listOf(3, 100), IteratorUtil.toSetBitsIterator(IteratorAggregation.bufferedand(*all())).asSequence().toList())
        assertEquals(2, IteratorUtil.cardinality(IteratorAggregation.bufferedand(4, *all())))
        assertEquals(4, IteratorUtil.cardinality(IteratorAggregation.bufferedxor(*all())))
        assertEquals(4, IteratorUtil.cardinality(IteratorAggregation.bufferedxor(4, *all())))
        assertEquals(128 - 4, IteratorUtil.cardinality(IteratorAggregation.not(a.getIteratingRLW())))

        val cursor = a.getIteratingRLW()
        val copy = cursor.clone()
        assertEquals(cursor.size(), cursor.getRunningLength() + cursor.getNumberOfLiteralWords())
        assertEquals(false, cursor.getRunningBit())
        assertEquals(0b1110L, cursor.getLiteralWordAt(0))
        cursor.discardFirstWords(1)
        assertEquals(4, IteratorUtil.cardinality(copy))
    }

    /** The example in the knowledge base's page on porting from JavaEWAH. */
    @Test
    fun theReadmesExample() {
        val bitmap = EWAHCompressedBitmap()
        bitmap.addStreamOfEmptyWords(true, 2)
        val other = EWAHCompressedBitmap.bitmapOf(3, 500)
        val changed = bitmap.xor(other)
        changed.trim()
        val i: IntIterator = changed.intIterator()
        assertEquals((0..127) - 3 + 500, i.drain())
    }

    @Test
    fun uncompressedBitsets() {
        val bits = BitSet.bitmapOf(1, 3, 5)
        val other = ImmutableBitSet(longArrayOf(0b1010_1000))
        assertEquals(2, bits.andcardinality(other))
        assertEquals(4, bits.orcardinality(other))
        assertEquals(2, bits.xorcardinality(other))
        assertEquals(1, bits.andNotcardinality(other))
        val copy = bits.clone()
        bits.and(other)
        assertEquals(listOf(3, 5), bits.intIterator().drain())
        bits.or(BitSet.bitmapOf(0))
        bits.xor(BitSet.bitmapOf(0, 1))
        bits.andNot(BitSet.bitmapOf(3))
        assertEquals(listOf(1, 5), bits.intIterator().drain())
        bits.unset(1)
        assertEquals(1, bits.cardinality())
        assertEquals(0, bits.unsetIntIterator().next())
        assertEquals(64, bits.size())
        assertTrue(BitSet(10).empty())
        assertEquals(3, copy.cardinality())
    }
}
