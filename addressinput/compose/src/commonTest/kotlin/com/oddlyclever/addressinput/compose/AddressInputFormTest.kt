package com.oddlyclever.addressinput.compose

import com.oddlyclever.addressinput.AddressData
import com.oddlyclever.addressinput.AddressField
import com.oddlyclever.addressinput.AddressHttpClient
import com.oddlyclever.addressinput.AddressProblemType
import com.oddlyclever.addressinput.CacheData
import com.oddlyclever.addressinput.ClientData
import com.oddlyclever.addressinput.FormOptions
import com.oddlyclever.addressinput.SimpleClientCacheManager
import kotlinx.coroutines.test.runTest
import kotlin.test.*

/** Pins the form's defaults: its labels and messages per country, its sub-region lookup, and which fields it shows. */
class AddressInputFormTest {

    @Test
    fun theCountryAndHiddenFieldsAreLeftOutOfTheFieldList() {
        val options = FormOptions().setHidden(AddressField.RECIPIENT).setHidden(AddressField.ORGANIZATION).createSnapshot()
        val order = listOf(AddressField.RECIPIENT, AddressField.ORGANIZATION, AddressField.ADDRESS_LINE_1, AddressField.LOCALITY, AddressField.COUNTRY)
        val shown = visibleFields(order, options)
        assertEquals(listOf(AddressField.ADDRESS_LINE_1, AddressField.LOCALITY), shown, "shown: $shown")
    }

    @Test
    fun theStreetsLinesAreHiddenLockedAndVerifiedAsTheStreet() {
        val lines = listOf(AddressField.ADDRESS_LINE_1, AddressField.ADDRESS_LINE_2)
        val order = lines + AddressField.LOCALITY
        assertEquals(order, visibleFields(order, FormOptions().createSnapshot()))
        assertEquals(listOf(AddressField.LOCALITY), visibleFields(order, FormOptions().setHidden(AddressField.STREET_ADDRESS).createSnapshot()))
        assertEquals(order - lines[1], visibleFields(order, FormOptions().setHidden(lines[1]).createSnapshot()))

        val locked = FormOptions().setReadonly(AddressField.STREET_ADDRESS).createSnapshot()
        assertEquals(lines, order.filter { isReadonly(it, locked) })

        assertEquals(listOf(AddressField.STREET_ADDRESS, null, AddressField.LOCALITY), order.map(::verifiedAs), "one street, so one problem")
    }

    @Test
    fun aCountryWithoutADefaultNameShowsItsCode() {
        assertEquals("Canada", getCountryName("CA"))
        assertEquals("PG", getCountryName("PG"))
    }


    @Test
    fun testGetFieldValue() {
        val address = AddressData.builder()
            .setCountry("US")
            .setAdminArea("CA")
            .setLocality("Mountain View")
            .setAddressLine1("1600 Amphitheatre Pkwy")
            .setPostalCode("94043")
            .setOrganization("Google")
            .setRecipient("John Doe")
            .build()

        assertEquals("US", address.getFieldValue(AddressField.COUNTRY))
        assertEquals("CA", address.getFieldValue(AddressField.ADMIN_AREA))
        assertEquals("Mountain View", address.getFieldValue(AddressField.LOCALITY))
        assertEquals("1600 Amphitheatre Pkwy", address.getFieldValue(AddressField.ADDRESS_LINE_1))
        assertEquals("94043", address.getFieldValue(AddressField.POSTAL_CODE))
        assertEquals("Google", address.getFieldValue(AddressField.ORGANIZATION))
        assertEquals("John Doe", address.getFieldValue(AddressField.RECIPIENT))
    }

    @Test
    fun testSetField() {
        val builder = AddressData.builder()
            .setField(AddressField.COUNTRY, "US")
            .setField(AddressField.ADMIN_AREA, "CA")
            .setField(AddressField.LOCALITY, "Mountain View")
            .setField(AddressField.ADDRESS_LINE_1, "1600 Amphitheatre Pkwy")
            .setField(AddressField.POSTAL_CODE, "94043")
            .setField(AddressField.ORGANIZATION, "Google")
            .setField(AddressField.RECIPIENT, "John Doe")

        val address = builder.build()
        assertEquals("US", address.postalCountry)
        assertEquals("CA", address.administrativeArea)
        assertEquals("Mountain View", address.locality)
        assertEquals("1600 Amphitheatre Pkwy", address.getAddressLine1())
        assertEquals("94043", address.postalCode)
        assertEquals("Google", address.organization)
        assertEquals("John Doe", address.recipient)
    }

    @Test
    fun testGetFieldLabel() {
        // US labels
        assertEquals("State", getFieldLabel(AddressField.ADMIN_AREA, "US"))
        assertEquals("ZIP Code", getFieldLabel(AddressField.POSTAL_CODE, "US"))
        assertEquals("City", getFieldLabel(AddressField.LOCALITY, "US"))

        // CA (Canada) labels
        assertEquals("Province", getFieldLabel(AddressField.ADMIN_AREA, "CA"))
        assertEquals("Postal Code", getFieldLabel(AddressField.POSTAL_CODE, "CA"))

        // JP (Japan) labels
        assertEquals("Prefecture", getFieldLabel(AddressField.ADMIN_AREA, "JP"))

        // Default labels
        assertEquals("Full Name", getFieldLabel(AddressField.RECIPIENT, "US"))
        assertEquals("Company / Organization", getFieldLabel(AddressField.ORGANIZATION, "US"))
    }

    @Test
    fun testGetProblemMessage() {
        assertEquals(
            "State is required",
            getProblemMessage(AddressProblemType.MISSING_REQUIRED_FIELD, "State")
        )
        assertEquals(
            "ZIP Code is not supported in this region",
            getProblemMessage(AddressProblemType.UNEXPECTED_FIELD, "ZIP Code")
        )
        assertEquals(
            "Invalid format for Postal Code",
            getProblemMessage(AddressProblemType.INVALID_FORMAT, "Postal Code")
        )
    }

    @Test
    fun testGetSubRegionName() {
        val subRegions = listOf("CA" to "California", "NY" to "New York")
        assertEquals("California", getSubRegionName("CA", subRegions))
        assertEquals("New York", getSubRegionName("NY", subRegions))
        assertEquals("TX", getSubRegionName("TX", subRegions)) // Falls back to code if not in list
        assertEquals("", getSubRegionName("", subRegions))
    }

    @Test
    fun testGetSubRegionsFromClientData() = runTest {
        val clientData = ClientData(CacheData(SimpleClientCacheManager(), MockHttpClient()))
        val subRegions = getSubRegions(clientData, "US")

        // US has 50+ states (sub-regions) defined in RegionDataConstants
        assertTrue(subRegions.isNotEmpty())
        val california = subRegions.firstOrNull { it.first == "CA" }
        assertNotNull(california)
        assertEquals("California", california.second)
    }

    private class MockHttpClient : AddressHttpClient {
        override suspend fun getJsonString(url: String, timeoutMillis: Long): String {
            if (url.endsWith("data/US")) {
                return """
                    {
                      "id": "data/US",
                      "sub_keys": "AL~AK~CA~NY",
                      "sub_names": "Alabama~Alaska~California~New York"
                    }
                """.trimIndent()
            }
            return ""
        }
    }
}
