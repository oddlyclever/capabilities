# kewah

EWAH compressed bitmaps for Kotlin Multiplatform: large sets of small integers held in little memory, and combined without unpacking them. kewah is a port of [JavaEWAH](https://github.com/lemire/javaewah) to common Kotlin, and it writes and reads exactly the bytes JavaEWAH does, which are also the bytes git uses for the bitmaps in its `.bitmap` pack index.

**Targets:** JVM · Android · iOS (arm64, simulator) · JS · wasmJs · macOS (arm64) · Linux (x64, arm64) · Windows (x64)

## Install

```kotlin
implementation("com.oddlyclever.kewah:kewah:0.0.10")
```

The package is `com.oddlyclever.kewah`. It depends on the Kotlin standard library only. There is no platform setup: everything is constructed directly, and Koin is not needed.

## What EWAH is

An EWAH bitmap stores a set of non-negative `Int` positions as 64-bit words, where a run of all-zero or all-one words is replaced by a count. Sparse sets and long runs therefore cost almost nothing, and `and`, `or`, `xor` and `andNot` work on the compressed words without decompressing them.

## Use

```kotlin
val evens = buildEwahBitmap { for (i in 0 until 1_000 step 2) set(i) }
val small = ewahBitmapOf(1, 2, 3, 4, 5)

val both = evens and small            // 2, 4
val either = evens or small
val onlyEvens = evens andNot small
val flipped = small.inv()             // the complement, within small.sizeInBits

4 in both                             // true
both[3]                               // false
both.cardinality                      // 2
both.firstSetBit                      // 2, or -1 when empty

for (position in either) println(position)   // ascending; iterator().nextInt() reads without boxing
val descending = either.reverseIterator()
val unset = small.unsetIterator()             // the clear positions below sizeInBits

evens.andCardinality(small)           // 2, without building the result
val shifted = small shl 10            // 11, 12, 13, 14, 15
val copy = small.copy()
```

Every operation that combines bitmaps returns a new one and leaves both operands as they were. A function that changes its receiver says so: `set`, `clear`, `addWord`, `trim`, `setSizeInBits`.

Set bits in increasing order where you can: a bit beyond the last is appended in constant time, and one before it rewrites the bitmap from there. A position must be between 0 and `Int.MAX_VALUE - 64`; anything else fails with `KewahException`.

`serialize()` gives the bytes, and `EwahBitmap.deserialize(source, offset)` reads a bitmap back from anywhere in a larger file.

## Not here

The 32-bit variant, and on the JVM, views over a `ByteBuffer` without copying and Java serialisation. None of them is needed for git, whose format is 64-bit.

## Documentation

The full documentation is in the module's section of the [knowledge base](../docs/knowledge/kewah/README.md), which is mirrored to the repository's wiki:

- [Building and Combining Bitmaps](../docs/knowledge/kewah/DOC-0041-building-and-combining-bitmaps.md): the fast path, many bitmaps at once, lazy cursors, and the uncompressed bitset.
- [The Serialised Format](../docs/knowledge/kewah/DOC-0042-the-serialised-format.md): the bytes, reading at an offset, and what malformed input does.
- [Porting from JavaEWAH](../docs/knowledge/kewah/DOC-0043-porting-from-javaewah.md): the compatibility names, and the calls that differ.

## For coding agents

The module ships an [Agent Skill](https://agentskills.io/specification), `com-oddlyclever-kewah-kewah`, for the agents of projects that depend on it: what the library is for, how it's meant to be called, and the mistakes that compile. It is written at [src/commonMain/skills/com-oddlyclever-kewah-kewah/SKILL.md](src/commonMain/skills/com-oddlyclever-kewah-kewah/SKILL.md) and published inside every sources jar, at `commonMain/skills/com-oddlyclever-kewah-kewah/`.

## Third-party code

kewah is derived from JavaEWAH, by Daniel Lemire and the JavaEWAH authors, under the Apache License 2.0. Every file derived from it says so in its header; `KewahException` is original to this module. See [LICENSE](LICENSE) and [NOTICE](NOTICE), which are also included under `META-INF` in every published jar.

The pack bitmap the tests read was written by git from JavaEWAH's own public repository; [the README beside it](src/commonTest/resources/git/README.md) says how.
