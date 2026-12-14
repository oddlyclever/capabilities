# Porting from JavaEWAH

DOC-0047 · 2026-12-13
Keywords: JavaEWAH, EWAHCompressedBitmap, com.googlecode.javaewah, jgit bitmap index, Java to Kotlin, IntIterator, IteratingRLW, FastAggregation, DataOutput, DataInput, not changes the bitmap, 32-bit variant

`com.oddlyclever.kewah.javaewah` has JavaEWAH's names, so code converted from Java compiles with only its imports changed. The code that comes first to mind is jgit's bitmap index, and every call it makes is in a test that compiles against the layer. Import `com.oddlyclever.kewah.javaewah.*` and nothing from `com.oddlyclever.kewah`:

```kotlin
import com.oddlyclever.kewah.javaewah.*

val bitmap = EWAHCompressedBitmap()
bitmap.addStreamOfEmptyWords(true, 2)
val other = EWAHCompressedBitmap.bitmapOf(3, 500)
val changed = bitmap.xor(other)
changed.trim()
val i: IntIterator = changed.intIterator()
while (i.hasNext()) println(i.next())
```

| JavaEWAH | Here |
|---|---|
| `EWAHCompressedBitmap`, `IntIterator`, `ChunkIterator`, `IteratingRLW` | The same names, for `EwahBitmap`, Kotlin's `IntIterator`, `ChunkIterator` and `IteratingRlw` |
| Its methods, such as `sizeInBits()`, `cardinality()`, `intIterator()`, `clone()`, `shift(b)` | Extension functions of the same names |
| `EWAHCompressedBitmap.or(...)`, `bitmapOf(...)`, `FastAggregation`, `IteratorAggregation`, `IteratorUtil` | The same calls |
| `datastructure.BitSet` and `ImmutableBitSet` | The same names, in this one package |
| `not()` | The same: it changes the bitmap. kewah's own `inv()` gives a new one |
| `serialize(DataOutput)`, `deserialize(DataInput)` | `serialize(bytes, offset)` and `deserialize(bytes, offset)`, which return how many bytes they wrote or read. Only the JVM has Java's streams. `deserialize` replaces what the bitmap held, as Java's does, but refuses malformed bytes |
| `set(i)` and `clear(i)` returning `boolean` | They return nothing |
| `IndexOutOfBoundsException` | `KewahException` |
| `Buffer`, `BitmapStorage`, `RunningLengthWord`, `EWAHIterator` and the `symmetric` package, the parts it is built from | Not public. `EwahBitmap.threshold` is the symmetric function they are there for |

It is for porting. New code reads better with kewah's own names, and code that mixes the two reads worst.
