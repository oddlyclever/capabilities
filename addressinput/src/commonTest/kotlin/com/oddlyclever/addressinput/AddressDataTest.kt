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

class AddressDataTest {

    @Test
    fun testAddressLineSimple() {
        val address = AddressData.builder()
            .setAddressLines(listOf("First line", "Second line"))
            .build()
        assertEquals(listOf("First line", "Second line"), address.addressLines)
    }

    @Test
    fun testManyAddressLines() {
        val lines = listOf(
            "First line", "Second line", "Third line", "Fourth line", "Last line"
        )
        val address = AddressData.builder()
            .setAddressLines(lines)
            .build()
        assertEquals(lines, address.addressLines)

        // When accessing via deprecated line getters, any lines after 2 are concatenated to the second.
        assertEquals("First line", address.getAddressLine1())
        assertEquals("Second line, Third line, Fourth line, Last line", address.getAddressLine2())
    }

    @Test
    fun testSetSingleAddressLine() {
        val address = AddressData.builder().setAddress("Address Line").build()
        assertEquals(listOf("Address Line"), address.addressLines)

        // When accessing via deprecated line getters, any missing lines return null.
        assertEquals("Address Line", address.getAddressLine1())
        assertNull(address.getAddressLine2())
    }

    @Test
    fun testAddressLineNormalisationTrimsWhitespace() {
        val address = AddressData.builder()
            .setAddressLines(listOf("\t\n  Line with whitespace around it \n  "))
            .build()
        assertEquals(listOf("Line with whitespace around it"), address.addressLines)
    }

    @Test
    fun testAddressLineNormalisationSplitsOnNewline() {
        val address = AddressData.builder()
            .setAddressLines(listOf("First line\nSecond line")).build()
        assertEquals(listOf("First line", "Second line"), address.addressLines)
    }

    @Test
    fun testAddressLineNormalisationExcludesNull() {
        val address = AddressData.builder()
            .setAddressLines(listOf(null, "First non-null line"))
            .build()
        assertEquals(listOf("First non-null line"), address.addressLines)
    }

    @Test
    fun testAddressLineNormalisationExcludesEmptyOrWhitespace() {
        val address = AddressData.builder()
            .setAddressLines(listOf("", "First non-empty line"))
            .build()
        assertEquals(listOf("First non-empty line"), address.addressLines)
    }

    @Test
    fun testAddressLineNormalisationComplex() {
        val address = AddressData.builder()
            .setAddressLines(listOf("  \n\t \t\n", "   \n   First non-empty line   \n   \t "))
            .build()
        assertEquals(listOf("First non-empty line"), address.addressLines)
    }

    @Test
    fun testAddressLineNormalisationManyEmbeddedLines() {
        val address = AddressData.builder()
            .setAddressLines(listOf("\nFirst line  \nSecond line  ", "\n  Third line\n Last line \t "))
            .build()
        assertEquals(listOf("First line", "Second line", "Third line", "Last line"), address.addressLines)
    }

    @Test
    fun testBuilderSplitsLinesLazily() {
        val address = AddressData.builder()
            .setAddressLines(listOf("First line\nSecond line"))
            // The first address line hasn't been split yet, so resetting the 2nd line does nothing.
            .setAddressLine2(null)
            .build()
        assertEquals(listOf("First line", "Second line"), address.addressLines)
    }

    @Test
    fun testBuilderDoesNotReindexFieldsOnRemoval() {
        val address = AddressData.builder()
            .setAddressLine1("First line (should be removed)")
            .setAddressLine2("Second line (should be removed)")
            // Removing the first line does not reindex the 2nd line to be the first line.
            .setAddressLine1(null)
            .setAddressLine2("Only line")
            .build()
        assertEquals(listOf("Only line"), address.addressLines)
    }

    @Test
    fun testNoAdminArea() {
        val address = AddressData.builder().build()
        assertNull(address.administrativeArea)
    }

    @Test
    fun testSetLanguageCode() {
        var address = AddressData.builder()
            .setCountry("TW")
            .setAdminArea("\u53F0\u5317\u5E02")  // Taipei City
            .setLocality("\u5927\u5B89\u5340")  // Da-an District
            .build()
        address = AddressData.builder(address).setLanguageCode("zh-latn").build()
        assertEquals("zh-latn", address.languageCode)
    }

    @Test
    fun testEqualsIsSymmetric() {
        val addressData1 = AddressData.builder().build()
        val addressData2 = AddressData.builder().build()

        assertEquals(addressData1, addressData2)
        assertEquals(addressData2, addressData1)
    }

    @Test
    fun testEqualsIsSymmetricNotEquals() {
        val addressData1 = AddressData.builder().setCountry("US").build()
        val addressData2 = AddressData.builder().build()

        assertNotEquals(addressData1, addressData2)
        assertNotEquals(addressData2, addressData1)
    }

    @Test
    fun testEqualsIsTransitive() {
        val addressData1 = AddressData.builder().build()
        val addressData2 = AddressData.builder().build()
        val addressData3 = AddressData.builder().build()

        assertEquals(addressData1, addressData2)
        assertEquals(addressData2, addressData3)
        assertEquals(addressData1, addressData3)
    }

    @Test
    fun testEqualsIsNullSafe() {
        val addressData1 = AddressData.builder().build()
        val addressData2: AddressData? = null
        assertNotEquals(addressData1, addressData2)
    }

    @Test
    fun testEqualsAndHashCodeCompareCountry() {
        val addressData1 = AddressData.builder().setCountry("X").build()
        val addressData2 = AddressData.builder().setCountry("Y").build()
        val addressData3 = AddressData.builder().setCountry("Y").build()

        assertNotEquals(addressData1, addressData2)
        assertNotEquals(addressData1.hashCode(), addressData2.hashCode())

        assertEquals(addressData2, addressData3)
        assertEquals(addressData2.hashCode(), addressData3.hashCode())
    }

    @Test
    fun testEqualsAndHashCodeCompareAddressLines() {
        val addressData1 = AddressData.builder().setAddress("X").build()
        val addressData2 = AddressData.builder().setAddress("Y").build()
        val addressData3 = AddressData.builder().setAddress("Y").build()

        assertNotEquals(addressData1, addressData2)
        assertNotEquals(addressData1.hashCode(), addressData2.hashCode())

        assertEquals(addressData2, addressData3)
        assertEquals(addressData2.hashCode(), addressData3.hashCode())
    }

    @Test
    fun testEqualsAndHashCodeCompareAdminArea() {
        val addressData1 = AddressData.builder().setAdminArea("X").build()
        val addressData2 = AddressData.builder().setAdminArea("Y").build()
        val addressData3 = AddressData.builder().setAdminArea("Y").build()

        assertNotEquals(addressData1, addressData2)
        assertNotEquals(addressData1.hashCode(), addressData2.hashCode())

        assertEquals(addressData2, addressData3)
        assertEquals(addressData2.hashCode(), addressData3.hashCode())
    }

    @Test
    fun testEqualsAndHashCodeCompareLocality() {
        val addressData1 = AddressData.builder().setLocality("X").build()
        val addressData2 = AddressData.builder().setLocality("Y").build()
        val addressData3 = AddressData.builder().setLocality("Y").build()

        assertNotEquals(addressData1, addressData2)
        assertNotEquals(addressData1.hashCode(), addressData2.hashCode())

        assertEquals(addressData2, addressData3)
        assertEquals(addressData2.hashCode(), addressData3.hashCode())
    }

    @Test
    fun testEqualsAndHashCodeCompareDependentLocality() {
        val addressData1 = AddressData.builder().setDependentLocality("X").build()
        val addressData2 = AddressData.builder().setDependentLocality("Y").build()
        val addressData3 = AddressData.builder().setDependentLocality("Y").build()

        assertNotEquals(addressData1, addressData2)
        assertNotEquals(addressData1.hashCode(), addressData2.hashCode())

        assertEquals(addressData2, addressData3)
        assertEquals(addressData2.hashCode(), addressData3.hashCode())
    }

    @Test
    fun testEqualsAndHashCodeComparePostalCode() {
        val addressData1 = AddressData.builder().setPostalCode("X").build()
        val addressData2 = AddressData.builder().setPostalCode("Y").build()
        val addressData3 = AddressData.builder().setPostalCode("Y").build()

        assertNotEquals(addressData1, addressData2)
        assertNotEquals(addressData1.hashCode(), addressData2.hashCode())

        assertEquals(addressData2, addressData3)
        assertEquals(addressData2.hashCode(), addressData3.hashCode())
    }

    @Test
    fun testEqualsAndHashCodeCompareSortingCode() {
        val addressData1 = AddressData.builder().setSortingCode("X").build()
        val addressData2 = AddressData.builder().setSortingCode("Y").build()
        val addressData3 = AddressData.builder().setSortingCode("Y").build()

        assertNotEquals(addressData1, addressData2)
        assertNotEquals(addressData1.hashCode(), addressData2.hashCode())

        assertEquals(addressData2, addressData3)
        assertEquals(addressData2.hashCode(), addressData3.hashCode())
    }

    @Test
    fun testEqualsAndHashCodeCompareOrganization() {
        val addressData1 = AddressData.builder().setOrganization("X").build()
        val addressData2 = AddressData.builder().setOrganization("Y").build()
        val addressData3 = AddressData.builder().setOrganization("Y").build()

        assertNotEquals(addressData1, addressData2)
        assertNotEquals(addressData1.hashCode(), addressData2.hashCode())

        assertEquals(addressData2, addressData3)
        assertEquals(addressData2.hashCode(), addressData3.hashCode())
    }

    @Test
    fun testEqualsAndHashCodeCompareRecipient() {
        val addressData1 = AddressData.builder().setRecipient("X").build()
        val addressData2 = AddressData.builder().setRecipient("Y").build()
        val addressData3 = AddressData.builder().setRecipient("Y").build()

        assertNotEquals(addressData1, addressData2)
        assertNotEquals(addressData1.hashCode(), addressData2.hashCode())

        assertEquals(addressData2, addressData3)
        assertEquals(addressData2.hashCode(), addressData3.hashCode())
    }

    @Test
    fun testEqualsAndHashCodeCompareLanguageCode() {
        val addressData1 = AddressData.builder().setLanguageCode("X").build()
        val addressData2 = AddressData.builder().setLanguageCode("Y").build()
        val addressData3 = AddressData.builder().setLanguageCode("Y").build()

        assertNotEquals(addressData1, addressData2)
        assertNotEquals(addressData1.hashCode(), addressData2.hashCode())

        assertEquals(addressData2, addressData3)
        assertEquals(addressData2.hashCode(), addressData3.hashCode())
    }
}
