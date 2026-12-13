/*
 * Derived from JavaEWAH (https://github.com/lemire/javaewah), Copyright 2009-2016 Daniel Lemire and the JavaEWAH
 * authors, licensed under the Apache License, Version 2.0. Ported to Kotlin Multiplatform for kewah; see NOTICE.
 */
package com.oddlyclever.kewah

import kotlin.random.Random
import kotlin.test.Test

/**
 * JavaEWAH's mutation fuzzer: two bitmaps, each paired with a reference bitset, take ten random mutations a round, and
 * both are validated after every one. A failing round names its seed, which reproduces it alone.
 */
class FuzzEwahTest {

    private class Mutation(val name: String, val apply: (Random, EwahBitSetPair, EwahBitSetPair) -> Unit)

    private fun binary(name: String, op: (EwahBitSetPair, EwahBitSetPair) -> Unit) =
        Mutation(name) { random, main, other -> if (random.nextDouble() < 0.5) op(main, other) else op(other, main) }

    private fun unary(name: String, op: (EwahBitSetPair, Int) -> Unit) =
        Mutation(name) { random, main, other ->
            val value = random.nextInt(100_000)
            if (random.nextDouble() < 0.5) op(main, value) else op(other, value)
        }

    private val mutations = listOf(
        binary("or") { a, b -> a.or(b) },
        binary("and") { a, b -> a.and(b) },
        binary("andNot") { a, b -> a.andNot(b) },
        binary("xor") { a, b -> a.xor(b) },
        unary("set") { a, v -> a.set(v) },
        unary("clearRandom") { a, v -> a.clear(v) },
    )

    private fun round(seed: Int) {
        val random = Random(seed)
        val main = EwahBitSetPair()
        val other = EwahBitSetPair()
        repeat(10) {
            val mutation = mutations[random.nextInt(mutations.size)]
            try {
                mutation.apply(random, main, other)
                main.validate()
                other.validate()
            } catch (e: Throwable) {
                throw AssertionError("Fuzz round with seed $seed failed after ${mutation.name}", e)
            }
        }
    }

    @Test
    fun testEwah() {
        // JavaEWAH runs a million rounds from fresh random seeds; 300 rounds from a fixed seed keep every target quick
        // and every failure reproducible.
        val seeds = Random(20_161_118)
        repeat(300) { round(seeds.nextInt()) }
    }
}
