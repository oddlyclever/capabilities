---
name: com-oddlyclever-kewah-kewah
description: >-
  Store and combine large sets of integers in little memory, in Kotlin
  Multiplatform: a compressed bitmap (bitset, bit array, bit vector) with fast
  AND, OR, XOR and AND NOT, counts without building the result, the items in at
  least k of many sets, and iteration in order. For a bitmap index, row ids,
  document ids, feature flags or any big set of small non-negative integers,
  instead of Set<Int>, BooleanArray or java.util.BitSet. Reads and writes the
  EWAH format byte for byte as JavaEWAH does, which is what git's .bitmap pack
  index holds, so use it to read one, and to port Java code that uses
  EWAHCompressedBitmap, such as jgit's, by changing the imports. Also an
  uncompressed, growable bitset for common code. Not a Roaring bitmap, and not
  safe to change from several threads.
license: Apache-2.0
metadata:
  version: "0.0.10"
  repository: https://github.com/oddlyclever/capabilities
---

# kewah

`com.oddlyclever.kewah:kewah`, package `com.oddlyclever.kewah`. Pure common Kotlin with no dependencies: JVM, Android, iOS, JS, wasmJs, macOS arm64, Linux x64 and arm64, Windows x64.

## What it solves

A set of row numbers, object positions or ids can hold millions of integers, and intersecting or merging several such sets should not mean unpacking them. An EWAH bitmap keeps long runs of "all in" and "all out" as a count and everything else as plain 64-bit words, so sparse and clustered sets are small, and sets are combined in their compressed form. Its bytes are JavaEWAH's, so an index written by Java code, or by git, reads the same on every target.

## How it is meant to be used

Build in increasing order, combine with infix functions, iterate with `for`:

```kotlin
val evens = buildEwahBitmap { for (i in 0 until 1_000 step 2) set(i) }
val small = ewahBitmapOf(1, 2, 3, 4, 5)

val both = evens and small              // also or, xor, andNot, and inv() for the complement
4 in both                               // true
both.cardinality                        // 2, a property
evens.andCardinality(small)             // the same count, without building the result
for (position in both) println(position)
```

Many at once, from `EwahBitmap`'s companion, each taking a vararg or an `Iterable`:

```kotlin
EwahBitmap.or(bitmaps)
EwahBitmap.threshold(2, a, b, c)        // set in at least two of them
EwahBitmap.bufferedOr(bitmaps)          // the same answer as or, faster for many dense ones
```

To and from bytes, at an offset, because a file often holds several back to back:

```kotlin
val bytes = bitmap.serialize()
val read = EwahBitmap.deserialize(file, offset)
read.bitmap
val next = offset + read.bytesRead
```

The format is big-endian: a 32-bit size in bits, a 32-bit count of words, the 64-bit words, then the 32-bit position of the last run-length word.

## Invariants and traps

**Setting bits out of order is slow, and nothing says so.** A bit beyond the last is appended at once; one before it rewrites the bitmap from there. Building from unsorted input takes time that grows with the square of its size. Sort first, or fill a `MutableBitSet` and go through it in order. Whole words are appended faster still, with `addWord` and `addEmptyWords`.

**`sizeInBits` is not how many bits are set, and it limits `inv()`.** It is one past the highest position the bitmap has been extended to. `ewahBitmapOf(1, 3).inv()` holds 0 and 2 and nothing beyond, because the bitmap ends at 4. To complement within a larger universe, call `setSizeInBits(size, false)` first. The number of bits set is `cardinality`.

**Equal bitmaps have the same set bits**, whatever their `sizeInBits`, so two that are equal may serialise to different bytes.

**`and`, `or`, `xor`, `andNot`, `inv` and `shl` return a new bitmap.** Ignoring the result does nothing. `set`, `clear`, `addWord`, `trim` and `setSizeInBits` change the one they are called on. `MutableBitSet` is the other way round: `andAssign`, `orAssign`, `xorAssign` and `andNotAssign` change it.

**A position must be from 0 to `Int.MAX_VALUE - 64`.** Anything else throws `KewahException`, as does malformed or truncated input, with `offset` saying where.

**Reading an `IteratingRlw` cursor uses it up**, along with every cursor it was made from. A second read finds it empty. Take a `copy()` first.

**A bitmap may not be changed by one thread while another uses it.** There is no lock. Reading one that nobody changes is safe.

**On Kotlin/JS it is slower than elsewhere**, since a 64-bit integer is emulated there.

## Porting from JavaEWAH

`com.oddlyclever.kewah.javaewah` has JavaEWAH's names: `EWAHCompressedBitmap`, `IntIterator`, `IteratingRLW`, `ChunkIterator`, `FastAggregation`, `IteratorAggregation`, `IteratorUtil`, `BitSet` and `ImmutableBitSet`, and extension functions such as `sizeInBits()`, `cardinality()`, `intIterator()`, `addStreamOfEmptyWords` and `not()`. Import `com.oddlyclever.kewah.javaewah.*` and nothing from `com.oddlyclever.kewah`, and code converted from Java keeps its calls. It is for that and not for new code, where both sets of names at once only confuse.

Four things differ there, and the first compiles without complaint where the result is not used:

- **`serialize` and `deserialize` work on a `ByteArray` and an offset**, not a `DataOutput` and a `DataInput`, and return how many bytes they wrote or read. `bitmap.serialize()` with no argument writes nothing anywhere: it returns a new array.
- **`set(i)` and `clear(i)` return nothing**, where Java's return a `boolean`.
- **Positions and input that JavaEWAH refuses with `IndexOutOfBoundsException`, or reads wrongly, throw `KewahException`.**
- **`not()` changes the bitmap, as JavaEWAH's does.** kewah's own `inv()` does not.

## What moved, and what it used to be called

This is the first release, so nothing has. The class is `EwahBitmap`, not `EWAHCompressedBitmap` and not under `com.googlecode.javaewah`, and what Java has as `sizeInBits()` and `cardinality()` are properties here.

## What it is not for

Reading a whole git `.bitmap` file: it reads the bitmaps inside one, not the header, the index of commits or the XOR chains. Roaring, Concise or WAH bitmaps, whose bytes differ. Values that are negative or 64-bit. JavaEWAH's 32-bit variant, its `ByteBuffer` views and Java serialisation, which are not here.
