package com.oddlyclever.addressinput

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.yield
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Pins that one [CacheData] can be shared by the whole app, or by every request of a server: lookups made at once from
 * several threads lose nothing, ask for each region once, and remember each failure.
 */
class CacheDataTest {

    /** The last part of each key asked for, in the order asked. */
    private class CountingHttpClient(private val answer: suspend (key: String) -> String) : AddressHttpClient {
        val asked = MutableStateFlow(emptyList<String>())

        override suspend fun getJsonString(url: String, timeoutMillis: Long): String {
            val key = url.substringAfter("ssl-address/")
            asked.update { it + key }
            return answer(key)
        }
    }

    private fun keys(count: Int): List<LookupKey> = List(count) { LookupKey.Builder("data/CA/R$it").build() }

    @Test
    fun regionsFetchedAtOnceAreAllKept() = runTest {
        repeat(ROUNDS) { round ->
            val http = CountingHttpClient { key -> """{"id":"$key","name":"$key"}""" }
            val cache = CacheData(http)
            val keys = keys(REGIONS)
            withContext(Dispatchers.Default) {
                keys.map { async { cache.fetchDynamicData(it, null, null); cache.getObj(it.toString()) } }.awaitAll()
            }

            val lost = keys.filter { cache.getObj(it.toString())?.get("id") != it.toString() }
            assertEquals(emptyList(), lost.map { it.toString() }, "round $round lost ${lost.size} of ${keys.size} regions")
        }
    }

    @Test
    fun failuresAtOnceAreAllRememberedAndNotAskedForAgain() = runTest {
        repeat(ROUNDS) { round ->
            val http = CountingHttpClient { throw IllegalStateException("offline") }
            val cache = CacheData(http)
            val keys = keys(REGIONS)
            repeat(2) {
                withContext(Dispatchers.Default) {
                    keys.map { async { assertNull(cache.fetchDynamicData(it, null, null)) } }.awaitAll()
                }
            }

            assertEquals(REGIONS, http.asked.value.size, "round $round asked again for a region that had failed")
        }
    }

    @Test
    fun aRegionWantedByManyAtOnceIsAskedForOnce() = runTest {
        val release = CompletableDeferred<Unit>()
        val http = CountingHttpClient { key -> release.await(); """{"id":"$key"}""" }
        val cache = CacheData(http)
        val key = keys(1).single()
        withContext(Dispatchers.Default) {
            val waiting = List(50) { async { cache.fetchDynamicData(key, null, null) } }
            while (http.asked.value.isEmpty()) yield()
            release.complete(Unit)
            waiting.awaitAll().forEach { assertNotNull(it, "every caller should get the region") }
        }
        assertEquals(listOf(key.toString()), http.asked.value)
    }

    private companion object {
        const val ROUNDS = 20
        const val REGIONS = 200
    }
}
