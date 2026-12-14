/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

import kotlin.random.Random

/** JavaEWAH's `synth.UniformDataGenerator`: sorted, distinct positions drawn uniformly. Seeded with Kotlin's [Random]. */
internal class UniformDataGenerator(seed: Int) {
    val rand: Random = Random(seed)

    /** [n] sorted, distinct positions below [max]. */
    fun generateUniform(n: Int, max: Int): IntArray {
        if (n * 2 > max) return negate(generateUniform(max - n, max), max)
        if (2048 * n > max) return generateUniformBitmap(n, max)
        return generateUniformHash(n, max)
    }

    private fun generateUniformHash(n: Int, max: Int): IntArray {
        check(n <= max) { "not possible" }
        val s = HashSet<Int>()
        while (s.size < n) s.add(rand.nextInt(max))
        return s.toIntArray().also { it.sort() }
    }

    private fun generateUniformBitmap(n: Int, max: Int): IntArray {
        check(n <= max) { "not possible" }
        val bs = BooleanArray(max)
        var cardinality = 0
        while (cardinality < n) {
            val v = rand.nextInt(max)
            if (!bs[v]) {
                bs[v] = true
                cardinality++
            }
        }
        val ans = IntArray(n)
        var pos = 0
        for (i in bs.indices) if (bs[i]) ans[pos++] = i
        return ans
    }

    private fun negate(x: IntArray, max: Int): IntArray {
        val ans = IntArray(max - x.size)
        var i = 0
        var c = 0
        for (v in x) {
            while (i < v) ans[c++] = i++
            ++i
        }
        while (c < ans.size) ans[c++] = i++
        return ans
    }
}

/** JavaEWAH's `synth.ClusteredDataGenerator`: sorted positions in clusters, the shape real bitmap indexes have. */
internal class ClusteredDataGenerator(seed: Int) {
    private val unidg = UniformDataGenerator(seed)

    /** [n] sorted, distinct positions below [max]. */
    fun generateClustered(n: Int, max: Int): IntArray {
        val array = IntArray(n)
        fillClustered(array, 0, n, 0, max)
        return array
    }

    private fun fillClustered(array: IntArray, offset: Int, length: Int, min: Int, max: Int) {
        val range = max - min
        if (range == length || length <= 10) {
            fillUniform(array, offset, length, min, max)
            return
        }
        val cut = length / 2 + if (range - length - 1 > 0) unidg.rand.nextInt(range - length - 1) else 0
        val p = unidg.rand.nextDouble()
        when {
            p < 0.25 -> {
                fillUniform(array, offset, length / 2, min, min + cut)
                fillClustered(array, offset + length / 2, length - length / 2, min + cut, max)
            }
            p < 0.5 -> {
                fillClustered(array, offset, length / 2, min, min + cut)
                fillUniform(array, offset + length / 2, length - length / 2, min + cut, max)
            }
            else -> {
                fillClustered(array, offset, length / 2, min, min + cut)
                fillClustered(array, offset + length / 2, length - length / 2, min + cut, max)
            }
        }
    }

    private fun fillUniform(array: IntArray, offset: Int, length: Int, min: Int, max: Int) {
        val v = unidg.generateUniform(length, max - min)
        for (k in v.indices) array[k + offset] = min + v[k]
    }
}
