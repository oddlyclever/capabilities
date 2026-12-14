package com.oddlyclever.addressinput

import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What verification finds with the service's data and without it, and what it asks the service for on the way. */
class StandardAddressVerifierTest {
    /** A service that knows Canada, with two of its provinces, and Hong Kong, whose areas list their districts. */
    private class Service(private val online: Boolean = true) : AddressHttpClient {
        val asked = mutableListOf<String>()

        override suspend fun getJsonString(url: String, timeoutMillis: Long): String {
            val key = url.substringAfter(SimpleClientCacheManager.PUBLIC_ADDRESS_SERVER + "/")
            asked += key
            if (!online) throw IllegalStateException("no network")
            return DATA[key] ?: "{}"
        }
    }

    private fun address(
        country: String = "CA", admin: String? = "ON", city: String? = "Toronto", postalCode: String? = "M5V 2T6", district: String? = null,
    ): AddressData = AddressData.builder()
        .setCountry(country).setAdminArea(admin).setLocality(city).setDependentLocality(district)
        .setAddressLines(listOf("1 Example Street")).setPostalCode(postalCode)
        .build()

    private suspend fun AddressHttpClient.problemsOf(vararg addresses: AddressData): List<Map<AddressField, AddressProblemType>> {
        val verifier = StandardAddressVerifier(FieldVerifier(ClientData(CacheData(this))))
        return addresses.map { address -> AddressProblems().also { verifier.verify(address, it) }.getProblems() }
    }

    @Test
    fun theServicesDataIsVerifiedAgainst() = runTest {
        val (valid, elsewhere, malformed, unknown, missing) = Service().problemsOf(
            address(),
            address(postalCode = "H2X 1Y4"),
            address(postalCode = "12345"),
            address(admin = "Nowhere"),
            address(postalCode = null),
        )
        assertEquals(emptyMap(), valid)
        assertEquals(mapOf(AddressField.POSTAL_CODE to AddressProblemType.MISMATCHING_VALUE), elsewhere, "a Quebec code in Ontario")
        assertEquals(mapOf(AddressField.POSTAL_CODE to AddressProblemType.INVALID_FORMAT), malformed)
        assertEquals(mapOf(AddressField.ADMIN_AREA to AddressProblemType.UNKNOWN_VALUE), unknown)
        assertEquals(mapOf(AddressField.POSTAL_CODE to AddressProblemType.MISSING_REQUIRED_FIELD), missing)
    }

    @Test
    fun withNoNetworkTheBundledDataIsVerifiedAgainst() = runTest {
        val (valid, missing, unexpected) = Service(online = false).problemsOf(
            address(),
            address(admin = null, postalCode = null),
            // The bundled format for Singapore has no administrative area.
            address(country = "SG", admin = "ON", city = null, postalCode = "546080"),
        )
        assertEquals(emptyMap(), valid, "a valid address was refused")
        assertEquals(
            mapOf(
                AddressField.ADMIN_AREA to AddressProblemType.MISSING_REQUIRED_FIELD,
                AddressField.POSTAL_CODE to AddressProblemType.MISSING_REQUIRED_FIELD,
            ),
            missing,
        )
        assertEquals(AddressProblemType.UNEXPECTED_FIELD, unexpected[AddressField.ADMIN_AREA])
    }

    @Test
    fun whatAPersonTypesIsNotSentWhereTheDataListsNoPlaces() = runTest {
        val service = Service()
        // As a form does: once for each letter.
        val typed = "Toronto".indices.map { address(city = "Toronto".take(it + 1)) }
        assertTrue(service.problemsOf(*typed.toTypedArray()).all { it.isEmpty() })
        assertEquals(listOf("data/CA", "data/CA/ON"), service.asked)

        // And below a city, where the country has a level there: Hong Kong lists its districts and nothing under them.
        val below = Service()
        below.problemsOf(address(country = "HK", admin = "香港島", city = "中西區", postalCode = null, district = "Sheung Wan"))
        assertEquals(listOf("data/HK", "data/HK/香港島", "data/HK/香港島/中西區"), below.asked)
    }

    @Test
    fun aPlaceTheDataListsIsAskedForByItsKeyOrEitherName() = runTest {
        for (city in listOf("中西區", "Central and Western District", "central and western district")) {
            val service = Service()
            val found = service.problemsOf(address(country = "HK", admin = "香港島", city = city, postalCode = null)).single()
            assertEquals(emptyMap(), found, city)
            assertTrue("data/HK/香港島/中西區" in service.asked, "$city: ${service.asked}")
        }
        val service = Service()
        val found = service.problemsOf(address(country = "HK", admin = "香港島", city = "Cent", postalCode = null)).single()
        assertEquals(mapOf(AddressField.LOCALITY to AddressProblemType.UNKNOWN_VALUE), found)
        assertEquals(listOf("data/HK", "data/HK/香港島"), service.asked)
    }

    private companion object {
        val DATA = mapOf(
            "data/CA" to """{"id":"data/CA","key":"CA","sub_keys":"ON~QC","sub_names":"Ontario~Quebec","zip":"[ABCEGHJKLMNPRSTVXY]\\d[ABCEGHJ-NPRSTV-Z] ?\\d[ABCEGHJ-NPRSTV-Z]\\d"}""",
            "data/CA/ON" to """{"id":"data/CA/ON","key":"ON","name":"Ontario","zip":"K|L|M|N|P"}""",
            "data/HK" to """{"id":"data/HK","key":"HK","lang":"zh-Hant","languages":"zh-Hant~en","sub_keys":"香港島~九龍","sub_lnames":"Hong Kong Island~Kowloon"}""",
            "data/HK/香港島" to """{"id":"data/HK/香港島","key":"香港島","sub_keys":"中西區~灣仔區","sub_lnames":"Central and Western District~Wan Chai District"}""",
            "data/HK/香港島/中西區" to """{"id":"data/HK/香港島/中西區","key":"中西區","lname":"Central and Western District"}""",
        )
    }
}
