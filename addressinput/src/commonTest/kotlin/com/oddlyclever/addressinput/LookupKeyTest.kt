/*
 * Copyright (C) 2010 Google Inc.
 * Copyright 2026 Oddly Clever Inc.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 *
 * Modifications: ported from the original Java implementation to Kotlin
 * Multiplatform. Structure and behaviour follow the original; the implementation
 * was rewritten in Kotlin.
 */
package com.oddlyclever.addressinput

import kotlin.test.*

class LookupKeyTest {
    private val ROOT_KEY = "data"
    private val ROOT_EXAMPLE_KEY = "examples"
    private val US_KEY = "data/US"
    private val HK_NEW_TERRITORIES_KEY_EN = "data/HK/New Territories--en"
    private val HK_DISTRICT_KEY_EN = "data/HK/New Territories/District--en"
    private val CALIFORNIA_KEY = "data/US/CA"
    private val EXAMPLE_LOCAL_US_KEY = "examples/US/local/_default"

    // Data key for Da-an District, Taipei Taiwan
    private val TW_KEY = "data/TW/\u53F0\u5317\u5E02/\u5927\u5B89\u5340"

    // Example key for TW's address (local script)
    private val TW_EXAMPLE_LOCAL_KEY = "examples/TW/local/_default"

    // Example key for TW's address (latin script)
    private val TW_EXAMPLE_LATIN_KEY = "examples/TW/latin/_default"

    private val RANDOM_KEY = "sdfIisooIFOOBAR"
    private val RANDOM_COUNTRY_KEY = "data/asIOSDxcowW"

    @Test
    fun testRootKey() {
        val key = LookupKey.Builder(LookupKey.KeyType.DATA).build()
        assertEquals(ROOT_KEY, key.toString())

        val key2 = LookupKey.Builder(key.toString()).build()
        assertEquals(ROOT_KEY, key2.toString())
    }

    @Test
    fun testLanguageKeysRoundTrip() {
        val key = LookupKey.Builder(HK_NEW_TERRITORIES_KEY_EN).build()
        assertEquals(HK_NEW_TERRITORIES_KEY_EN, key.toString())

        val districtKey = LookupKey.Builder(HK_DISTRICT_KEY_EN).build()
        assertEquals(HK_DISTRICT_KEY_EN, districtKey.toString())
    }

    @Test
    fun testDataKeys() {
        val key = LookupKey.Builder(US_KEY).build()
        assertEquals(US_KEY, key.toString())

        val key2 = LookupKey.Builder(CALIFORNIA_KEY).build()
        assertEquals(CALIFORNIA_KEY, key2.toString())
    }

    @Test
    fun testExampleRootKeys() {
        val key = LookupKey.Builder(LookupKey.KeyType.EXAMPLES).build()
        assertEquals(ROOT_EXAMPLE_KEY, key.toString())
    }

    @Test
    fun testExampleKeys() {
        val address = AddressData.builder().setCountry("US").setLanguageCode("en").build()

        var key = LookupKey.Builder(LookupKey.KeyType.EXAMPLES).setAddressData(address).build()
        assertEquals(EXAMPLE_LOCAL_US_KEY, key.toString())

        key = LookupKey.Builder(EXAMPLE_LOCAL_US_KEY).build()
        assertEquals(EXAMPLE_LOCAL_US_KEY, key.toString())
    }

    @Test
    fun testKeyWithWrongScriptType() {
        val wrongScript = "examples/US/asdfasdfasdf/_default"
        assertFails {
            LookupKey.Builder(wrongScript).build()
        }
    }

    @Test
    fun testKeyStringWithAdditionalTokenIsConsideredPartOfName() {
        val stringWithExtraToken = "data/BR/TO/Palmas/Plano Diretor S/N"
        val key = LookupKey.Builder(stringWithExtraToken).build()
        assertEquals(
            "Plano Diretor S/N", key.getValueForUpperLevelField(AddressField.DEPENDENT_LOCALITY)
        )
    }

    @Test
    fun testKeyStringWithMultipleExtraTokensIsConsideredPartOfName() {
        val stringWithTwoExtraTokens = "data/BR/TO/Palmas/Couple/Of/Slashes"
        val key = LookupKey.Builder(stringWithTwoExtraTokens).build()
        assertEquals(
            "Couple/Of/Slashes", key.getValueForUpperLevelField(AddressField.DEPENDENT_LOCALITY)
        )
    }

    @Test
    fun testFallbackToCountry() {
        // Admin Area is missing.
        val address = AddressData.builder().setCountry("US").setLocality("Mt View").build()

        var key = LookupKey.Builder(LookupKey.KeyType.DATA).setAddressData(address).build()
        println("testFallbackToCountry - ACTUAL KEY 1: '${key.toString()}'")

        assertEquals(
            US_KEY,
            key.toString(),
            "locality should be omitted since admin area is not specified"
        )

        // Tries key string with the same problem (missing Admin Area).
        key = LookupKey.Builder("data/US//Mt View").build()
        println("testFallbackToCountry - ACTUAL KEY 2: '${key.toString()}'")

        assertEquals(
            US_KEY,
            key.toString(),
            "locality should be omitted since admin area is not specified"
        )
    }

    @Test
    fun testNonUsAddress() {
        var address = AddressData.builder()
            .setCountry("TW")
            .setAdminArea("\u53F0\u5317\u5E02")  // Taipei City
            .setLocality("\u5927\u5B89\u5340")  // Da-an District
            .build()

        var key = LookupKey.Builder(LookupKey.KeyType.DATA).setAddressData(address).build()
        assertEquals(TW_KEY, key.toString())

        key = LookupKey.Builder(LookupKey.KeyType.EXAMPLES).setAddressData(address).build()
        assertEquals(TW_EXAMPLE_LOCAL_KEY, key.toString())

        address = AddressData.builder(address).setLanguageCode("zh-latn").build()
        key = LookupKey.Builder(LookupKey.KeyType.EXAMPLES).setAddressData(address).build()
        assertEquals(TW_EXAMPLE_LATIN_KEY, key.toString())
    }

    @Test
    fun testGetKeyForUpperLevelFieldWithDataKey() {
        val address = AddressData.builder()
            .setCountry("US")
            .setAdminArea("CA")
            .setLocality("Mt View")
            .build()

        val key = LookupKey.Builder(LookupKey.KeyType.DATA).setAddressData(address).build()
        var newKey = key.getKeyForUpperLevelField(AddressField.COUNTRY)
        assertNotNull(newKey)
        assertEquals("data/US", newKey.toString())

        newKey = key.getKeyForUpperLevelField(AddressField.ADMIN_AREA)
        assertNotNull(newKey)
        assertEquals("data/US/CA", newKey.toString())
        assertEquals("data/US/CA/Mt View", key.toString())

        newKey = key.getKeyForUpperLevelField(AddressField.LOCALITY)
        assertNotNull(newKey)
        assertEquals("data/US/CA/Mt View", newKey.toString())

        newKey = key.getKeyForUpperLevelField(AddressField.DEPENDENT_LOCALITY)
        assertNull(newKey)

        newKey = key.getKeyForUpperLevelField(AddressField.RECIPIENT)
        assertNull(newKey)
    }

    @Test
    fun testGetKeyForUpperLevelFieldWithExampleKey() {
        val key = LookupKey.Builder("examples/US/latin/_default").build()

        assertFails {
            key.getKeyForUpperLevelField(AddressField.COUNTRY)
        }
    }

    @Test
    fun testGetParentKeyStartingFromAddressWithLanguageSpecified() {
        val address = AddressData.builder().setCountry("US")
            .setAdminArea("CA")
            .setLocality("Mt View")
            .setDependentLocality("El Camino")
            .setLanguageCode("en")
            .build()

        var key = LookupKey.Builder(LookupKey.KeyType.DATA).setAddressData(address).build()
        assertEquals("data/US/CA/Mt View/El Camino--en", key.toString())

        key = key.getParentKey()!!
        assertEquals("data/US/CA/Mt View--en", key.toString())

        key = key.getParentKey()!!
        assertEquals("data/US/CA--en", key.toString())

        key = key.getParentKey()!!
        assertEquals("data/US--en", key.toString())

        key = key.getParentKey()!!
        assertEquals("data", key.toString())

        val finalKey = key.getParentKey()
        assertNull(finalKey)
    }

    @Test
    fun testGetParentKeyStartingFromAddress() {
        val address = AddressData.builder()
            .setCountry("US")
            .setAdminArea("CA")
            .setLocality("Mt View")
            .setDependentLocality("El Camino")
            .build()

        var key = LookupKey.Builder(LookupKey.KeyType.DATA).setAddressData(address).build()
        assertEquals("data/US/CA/Mt View/El Camino", key.toString())

        key = key.getParentKey()!!
        assertEquals("data/US/CA/Mt View", key.toString())

        key = key.getParentKey()!!
        assertEquals("data/US/CA", key.toString())

        key = key.getParentKey()!!
        assertEquals("data/US", key.toString())

        key = key.getParentKey()!!
        assertEquals("data", key.toString())

        val finalKey = key.getParentKey()
        assertNull(finalKey)
    }

    @Test
    fun testInvalidKeyTypeWillFail() {
        assertFails {
            LookupKey.Builder(RANDOM_KEY).build()
        }
    }

    @Test
    fun testWeDoNotVerifyKeyName() {
        val key = LookupKey.Builder(RANDOM_COUNTRY_KEY).build()
        assertEquals(RANDOM_COUNTRY_KEY, key.toString())
    }

    @Test
    fun testHash() {
        val keys = arrayOf(ROOT_KEY, ROOT_EXAMPLE_KEY, US_KEY, CALIFORNIA_KEY)
        val map = mutableMapOf<LookupKey, String>()

        for (key in keys) {
            map[LookupKey.Builder(key).build()] = key
        }

        for (key in keys) {
            assertTrue(map.containsKey(LookupKey.Builder(key).build()))
            assertEquals(key, map[LookupKey.Builder(key).build()])
        }
        assertFalse(map.containsKey(LookupKey.Builder(RANDOM_COUNTRY_KEY).build()))
    }

    @Test
    fun testGetValueForUpperLevelField() {
        val key = LookupKey.Builder("data/US/CA").build()
        assertEquals("US", key.getValueForUpperLevelField(AddressField.COUNTRY))
    }

    @Test
    fun testGetValueForUpperLevelFieldInvalid() {
        val key = LookupKey.Builder("data").build()
        assertEquals("", key.getValueForUpperLevelField(AddressField.COUNTRY))
        val key2 = LookupKey.Builder("data/").build()
        assertEquals("", key2.getValueForUpperLevelField(AddressField.COUNTRY))
    }
}
