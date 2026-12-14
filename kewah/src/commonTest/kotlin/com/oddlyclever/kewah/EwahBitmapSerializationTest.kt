/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Serialisation in JavaEWAH's big-endian format: a 32-bit size in bits, a 32-bit word count, the 64-bit words, and the
 * 32-bit position of the last run-length word. JavaEWAH's own tests went through DataOutput and DataInput; these go
 * through byte arrays, from an offset, and through truncated and malformed input.
 */
class EwahBitmapSerializationTest {

    private fun hex(s: String): ByteArray =
        s.replace(" ", "").chunked(2).map { it.toInt(16).toByte() }.toByteArray()

    @Test
    fun singleBitHasTheExpectedBytes() {
        // One run-length word saying "no run, one literal word" (1 << 33), then the literal with bit 1 set.
        val expected = hex("00000002 00000002 0000000200000000 0000000000000002 00000000")
        val bitmap = ewahBitmapOf(1)
        assertContentEquals(expected, bitmap.serialize())
        assertEquals(expected.size, bitmap.serializedSizeInBytes)
        assertEquals(bitmap, EwahBitmap.deserialize(expected).bitmap)
    }

    @Test
    fun emptyBitmapRoundTrips() {
        val bitmap = EwahBitmap()
        val bytes = bitmap.serialize()
        assertEquals(bitmap.serializedSizeInBytes, bytes.size)
        val restored = EwahBitmap.deserialize(bytes)
        assertEquals(bitmap, restored.bitmap)
        assertEquals(bytes.size, restored.bytesRead)
        assertEquals(0, restored.bitmap.sizeInBits)
    }

    @Test
    fun fuzzedBitmapsRoundTrip() {
        val random = Random(42)
        repeat(200) {
            val bitmap = EwahBitmap()
            var position = 0
            repeat(random.nextInt(200)) {
                position += 1 + random.nextInt(if (random.nextBoolean()) 8 else 5000)
                bitmap.set(position)
            }
            if (random.nextBoolean()) bitmap.setSizeInBits(bitmap.sizeInBits + random.nextInt(500), random.nextBoolean())
            val bytes = bitmap.serialize()
            val restored = EwahBitmap.deserialize(bytes)
            assertEquals(bitmap, restored.bitmap)
            assertEquals(bitmap.sizeInBits, restored.bitmap.sizeInBits)
            assertEquals(bytes.size, restored.bytesRead)
            assertContentEquals(bytes, restored.bitmap.serialize())
        }
    }

    @Test
    fun restoredBitmapCanStillBeAppendedTo() {
        val bitmap = ewahBitmapOf(3, 70, 900)
        val restored = EwahBitmap.deserialize(bitmap.serialize()).bitmap
        restored.set(5000)
        bitmap.set(5000)
        assertEquals(bitmap, restored)
    }

    @Test
    fun deserializesFromAnOffsetInsideALargerArray() {
        val first = ewahBitmapOf(1, 2, 3, 1000)
        val second = ewahBitmapOf(64, 128, 100_000)
        val a = first.serialize()
        val b = second.serialize()
        val junk = 7
        val buffer = ByteArray(junk + a.size + b.size + junk) { 0x5A }
        a.copyInto(buffer, junk)
        b.copyInto(buffer, junk + a.size)

        val readFirst = EwahBitmap.deserialize(buffer, junk)
        assertEquals(first, readFirst.bitmap)
        assertEquals(a.size, readFirst.bytesRead)

        val readSecond = EwahBitmap.deserialize(buffer, junk + readFirst.bytesRead)
        assertEquals(second, readSecond.bitmap)
        assertEquals(b.size, readSecond.bytesRead)
    }

    @Test
    fun serializesIntoAnOffsetInsideALargerArray() {
        val bitmap = ewahBitmapOf(9, 99, 999)
        val expected = bitmap.serialize()
        val destination = ByteArray(expected.size + 10) { 0x11 }
        val written = bitmap.serializeInto(destination, 4)
        assertEquals(expected.size, written)
        assertContentEquals(expected, destination.copyOfRange(4, 4 + written))
        assertContentEquals(ByteArray(4) { 0x11 }, destination.copyOfRange(0, 4))
        assertContentEquals(ByteArray(6) { 0x11 }, destination.copyOfRange(4 + written, destination.size))
    }

    @Test
    fun serializingIntoTooSmallAnArrayFails() {
        val bitmap = ewahBitmapOf(9, 99, 999)
        assertKewahFailure { bitmap.serializeInto(ByteArray(bitmap.serializedSizeInBytes - 1)) }
        assertKewahFailure { bitmap.serializeInto(ByteArray(bitmap.serializedSizeInBytes), 1) }
    }

    @Test
    fun everyTruncationFailsWithAnOffset() {
        val bytes = ewahBitmapOf(1, 64, 1000, 100_000).serialize()
        for (length in 0 until bytes.size) {
            val failure = assertKewahFailure { EwahBitmap.deserialize(bytes.copyOf(length)) }
            assertNotNull(failure.offset, "truncated to $length bytes")
        }
    }

    @Test
    fun truncationAfterAnOffsetFails() {
        val bytes = ewahBitmapOf(1, 64, 1000).serialize()
        val buffer = ByteArray(3 + bytes.size - 1)
        bytes.copyInto(buffer, 3, 0, bytes.size - 1)
        val failure = assertKewahFailure { EwahBitmap.deserialize(buffer, 3) }
        assertNotNull(failure.offset)
    }

    @Test
    fun negativeWordCountFails() {
        val bytes = hex("00000040 FFFFFFFF 00000000")
        val failure = assertKewahFailure { EwahBitmap.deserialize(bytes) }
        assertNotNull(failure.offset)
    }

    @Test
    fun runningLengthWordPositionOutsideTheWordsFails() {
        val bytes = ewahBitmapOf(1).serialize()
        // The last four bytes are the run-length word's position; with two words, position 2 is past the end.
        val bad = bytes.copyOf()
        bad[bad.size - 1] = 2
        val failure = assertKewahFailure { EwahBitmap.deserialize(bad) }
        assertNotNull(failure.offset)
        val negative = bytes.copyOf()
        for (i in negative.size - 4 until negative.size) negative[i] = 0xFF.toByte()
        assertNotNull(assertKewahFailure { EwahBitmap.deserialize(negative) }.offset)
    }

    @Test
    fun offsetOutsideTheArrayFails() {
        val bytes = ewahBitmapOf(1).serialize()
        assertKewahFailure { EwahBitmap.deserialize(bytes, bytes.size) }
        assertKewahFailure { EwahBitmap.deserialize(bytes, -1) }
    }
}
