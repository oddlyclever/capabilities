package com.oddlyclever.addressinput

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** Pins how a country's sub-regions are read from the region data, and translated between key and name. */
class SubRegionsTest {

    private val canada = listOf(SubRegion("ON", "Ontario"), SubRegion("QC", "Quebec"))

    @Test
    fun subRegionsPairEachKeyWithItsName() = runTest {
        val clientData = ClientData(CacheData(SimpleClientCacheManager(), FixedHttpClient))
        val regions = clientData.subRegions("XA")
        assertEquals(listOf(SubRegion("N", "North"), SubRegion("S", "South")), regions, "regions: $regions")
    }

    @Test
    fun aCountryWithNoDataHasNoSubRegions() = runTest {
        val clientData = ClientData(CacheData(SimpleClientCacheManager(), FixedHttpClient))
        val regions = clientData.subRegions("XB")
        assertEquals(emptyList(), regions, "regions: $regions")
    }

    @Test
    fun keyForMatchesAKeyOrANameWithoutRegardToCase() {
        assertEquals("ON", canada.keyFor("Ontario"))
        assertEquals("ON", canada.keyFor(" ontario "))
        assertEquals("QC", canada.keyFor("qc"))
        assertNull(canada.keyFor("Nunavut"), "an unknown region has no key")
        assertNull(canada.keyFor(""), "an empty value has no key")
    }

    @Test
    fun nameForFallsBackToTheKeySoAValueIsNeverLost() {
        assertEquals("Ontario", canada.nameFor("ON"))
        assertEquals("NU", canada.nameFor("NU"))
        assertNull(canada.nameFor(null))
    }

    private object FixedHttpClient : AddressHttpClient {
        override suspend fun getJsonString(url: String, timeoutMillis: Long): String = when {
            url.endsWith("data/XA") -> """{"id":"data/XA","sub_keys":"N~S","sub_names":"North~South"}"""
            else -> error("no data for $url")
        }
    }
}
