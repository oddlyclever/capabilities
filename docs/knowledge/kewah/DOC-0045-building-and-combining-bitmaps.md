# Building and Combining Bitmaps

DOC-0045 · 2026-12-13
Keywords: compressed bitmap, EWAH, bitset, set bits in order, slow set, addWord, addEmptyWords, union of many bitmaps, intersection, threshold, at least k of n, bufferedOr, lazy iterator, IteratingRlw, cursor consumed, MutableBitSet, andAssign

How to build a bitmap quickly, combine many at once, and combine them lazily. Every operation that combines bitmaps returns a new one and leaves its operands as they were.

## Setting bits, and the fast path

Bits can be set and cleared in any order. Setting a bit at or beyond the current size in bits appends it in constant time; setting or clearing one below that rewrites the bitmap from that point, in time proportional to its compressed size. Build large bitmaps in increasing order.

Words can also be appended directly, which is how an index builder avoids touching bits at all:

```kotlin
val bitmap = EwahBitmap()
bitmap.addEmptyWords(false, 1_000)    // 64,000 clear bits, stored as one count
bitmap.addLiteralWord(0b1011L)        // the next 64 bits, as given
bitmap.addWord(-1L)                   // 64 set bits, merged into a run
```

A position must be between 0 and `Int.MAX_VALUE - 64`; anything else fails with `KewahException`.

## Many bitmaps at once

```kotlin
val a = ewahBitmapOf(1, 2, 3, 100)
val b = ewahBitmapOf(2, 3, 4, 100)
val c = ewahBitmapOf(3, 4, 5, 100)

EwahBitmap.and(a, b, c)               // 3, 100
EwahBitmap.or(listOf(a, b, c))        // 1, 2, 3, 4, 5, 100: a vararg or any Iterable
EwahBitmap.xor(a, b, c)               // 1, 3, 5, 100
EwahBitmap.threshold(2, a, b, c)      // 2, 3, 4, 100: set in at least two of them
EwahBitmap.andCardinality(a, b, c)    // 2, without building the result
EwahBitmap.orCardinality(a, b, c)     // 6
```

These follow the binary operations' rules: each returns a new bitmap and leaves its inputs as they were, and the result's `sizeInBits` is the largest among them. No bitmaps give an empty bitmap, and one gives a copy of it.

`bufferedAnd`, `bufferedOr` and `bufferedXor` give the same answers by another route, a pass at a time over an uncompressed buffer of `bufferWords` words, which is faster for many dense bitmaps:

```kotlin
EwahBitmap.bufferedOr(bitmaps, bufferWords = 4_096)
```

## Lazily, over cursors

`iteratingRlw()` gives a cursor over a bitmap's compressed words. The cursor functions combine cursors into a cursor that computes its words only as it is read, so aggregates can nest without building anything in between:

```kotlin
val cursor = IteratingRlw.and(
    IteratingRlw.or(a.iteratingRlw(), b.iteratingRlw()),
    c.iteratingRlw(),
)                                     // nothing computed yet
for (bit in cursor) println(bit)      // 3, 4, 100
```

`toEwahBitmap()`, `cardinality()` and iteration read what remains under a cursor, and `inv()` complements one. Reading a cursor consumes it, and the cursors it was made from, as reading an `Iterator` does; `copy()` first to keep one. A cursor does not know where its last word's bits end, so `toEwahBitmap()` gives a `sizeInBits` of whole words.

JavaEWAH's lazy `and` of three or more cursors can give a wrong answer when a buffer is shorter than a run of empty words in the third or a later cursor; kewah's does not.

## The uncompressed bitset

`MutableBitSet` is a plain word-array bitset, with `BitSet` as its read-only view and `ImmutableBitSet` as a read-only copy over words. Its combining functions change it in place and are named for it: `andAssign`, `orAssign`, `xorAssign`, `andNotAssign`.

```kotlin
val bits = mutableBitSetOf(1, 3, 5)
bits[7] = true
bits.andAssign(mutableBitSetOf(3, 7))   // bits is now 3, 7
bits.nextSetBit(4)                      // 7, or -1 when there is none
```
