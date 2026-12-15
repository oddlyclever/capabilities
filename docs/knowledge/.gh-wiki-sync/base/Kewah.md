# kewah

The full documentation of [`kewah`](https://github.com/oddlyclever/capabilities/blob/HEAD/kewah/README.md): EWAH compressed bitmaps in common Kotlin, with the bytes JavaEWAH and git write. Its README covers installing it and a first use, and its KDoc is the API reference; this section covers the rest.

## Using it

- [Building and Combining Bitmaps](Kewah-Building-And-Combining-Bitmaps): the fast path, whole words, many bitmaps at once, lazy cursors, and the uncompressed bitset.
- [The Serialised Format](Kewah-The-Serialised-Format): the bytes, reading a bitmap out of a larger file, and what malformed input does.
- [Porting from JavaEWAH](Kewah-Porting-From-Javaewah): the compatibility package, and the calls that differ.

## Why it is built this way

- **The same bytes as JavaEWAH, checked rather than assumed.** The tests hold the lengths, hashes and sizes JavaEWAH gives for a set of bitmaps, and a pack bitmap index written by git, and every target reproduces them.
- **Two sets of names.** kewah's own API is Kotlin: infix operations, properties, builders. JavaEWAH's names are in a package of their own, so ported code compiles without the two being mixed in new code.
- **One failure type.** A bad position and malformed input both throw `KewahException`, so no target leaks its own index-out-of-bounds error.

## Where it has been run

| Target | Tests |
|---|---|
| JVM | Run |
| Android | Run on the JVM, as host tests |
| iosSimulatorArm64, macosArm64 | Run |
| iosArm64 | Compiled; the simulator runs the same code |
| JS, wasmJs | Run in headless Chrome |
| linuxX64, linuxArm64 | Run, on Debian 13 in containers |
| mingwX64 | Run, on Windows 10 |

A new page about this module alone goes here, numbered like every other document in the knowledge base. Knowledge that spans several modules goes in the shared sections instead.
