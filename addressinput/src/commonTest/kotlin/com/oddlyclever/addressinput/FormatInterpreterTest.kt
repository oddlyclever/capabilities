package com.oddlyclever.addressinput

import kotlin.test.Test
import kotlin.test.assertEquals

/** How an address is laid out, and which fields a country's form has, from the bundled formats. */
class FormatInterpreterTest {
    private val interpreter = FormatInterpreter(FormOptions().createSnapshot())

    @Test
    fun anEnvelopeFollowsTheCountrysFormat() {
        val canada = AddressData.builder()
            .setCountry("CA").setAdminArea("ON").setLocality("Sault Ste. Marie")
            .setAddressLines(listOf("1 Example Street")).setPostalCode("P6A 6J8")
            .build()
        assertEquals(listOf("1 Example Street", "Sault Ste. Marie ON P6A 6J8"), interpreter.getEnvelopeAddress(canada))

        val germany = AddressData.builder()
            .setCountry("DE").setLocality("Berlin").setRecipient("A. Person")
            .setAddressLines(listOf("Beispielstraße 1", "Hinterhaus")).setPostalCode("10115")
            .build()
        assertEquals(listOf("A. Person", "Beispielstraße 1", "Hinterhaus", "10115 Berlin"), interpreter.getEnvelopeAddress(germany))
    }

    @Test
    @Suppress("DEPRECATION") // The street comes as its two lines.
    fun aFormsFieldsComeInTheCountrysOrder() {
        assertEquals(
            listOf(
                AddressField.RECIPIENT, AddressField.ORGANIZATION, AddressField.ADDRESS_LINE_1, AddressField.ADDRESS_LINE_2,
                AddressField.LOCALITY, AddressField.ADMIN_AREA, AddressField.POSTAL_CODE,
            ),
            interpreter.getAddressFieldOrder(LookupKey.ScriptType.LOCAL, "CA"), // privacy-check: allow
        )
        assertEquals(
            setOf(AddressField.COUNTRY, AddressField.STREET_ADDRESS, AddressField.LOCALITY, AddressField.ADMIN_AREA, AddressField.POSTAL_CODE),
            FormatInterpreter.getRequiredFields("CA"),
        )
    }

    @Test
    fun everyCountrysFormatCanBeRead() {
        for (country in RegionDataConstants.getCountryFormatMap().keys) {
            interpreter.getAddressFieldOrder(LookupKey.ScriptType.LOCAL, country) // privacy-check: allow
            interpreter.getAddressFieldOrder(LookupKey.ScriptType.LATIN, country)
            FormatInterpreter.getRequiredFields(country)
        }
    }
}
