# C git pack bitmap fixture

`pack.bitmap` is a pack bitmap index written by C git, used to check that kewah reads the EWAH bitmaps git writes. Its bytes are also embedded in `GitBitmapFixture.kt`, so targets without file access can read it; a JVM test checks the two copies agree.

Made with git 2.56.1, from a shallow clone of JavaEWAH's own public repository (Apache-2.0) at tag `JavaEWAH-1.2.3`, depth 60, which packs 482 objects:

```sh
git clone --depth 60 --branch JavaEWAH-1.2.3 https://github.com/lemire/javaewah.git repo
cd repo
git -c pack.writeBitmapHashCache=false -c pack.writeBitmapLookupTable=false repack -a -d -b
cp .git/objects/pack/pack-*.bitmap pack.bitmap
```

The hash cache and lookup table are switched off so the file holds only what git's documented bitmap format requires: the header, the four type-index bitmaps, the bitmap entries and the trailing checksum.

The layout, from git's `Documentation/technical/bitmap-format.adoc`:

1. the signature `BITM`, a 16-bit version (1), 16-bit flags, a 32-bit entry count, and the 20-byte SHA-1 of the pack;
2. four EWAH bitmaps in JavaEWAH's serialised format, for commits, trees, blobs and tags;
3. for each entry, a 32-bit object position, an 8-bit XOR offset, 8-bit flags, and an EWAH bitmap;
4. a 20-byte checksum of the file.

The expected values in `GitBitmapFixture.kt` are what JavaEWAH 1.2.3 reads from this file, built from that tag's source.
