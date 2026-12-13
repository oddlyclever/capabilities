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

import com.oddlyclever.addressinput.LookupKey.ScriptType

class StandardAddressVerifier(
    private val rootVerifier: FieldVerifier,
    private val problemMap: Map<AddressField, List<AddressProblemType>> = StandardChecks.PROBLEM_MAP
) {

    suspend fun verify(address: AddressData, problems: AddressProblems) {
        verifyFields(address, problems, AddressField.values().toSet())
    }

    suspend fun verifyFields(
        address: AddressData,
        problems: AddressProblems,
        addressFieldsToVerify: Set<AddressField>
    ) {
        var v = rootVerifier

        var script: ScriptType? = null
        val langCode = address.languageCode
        if (langCode != null) {
            script = if (Util.isExplicitLatinScript(langCode)) {
                ScriptType.LATIN
            } else {
                ScriptType.LOCAL // privacy-check: allow
            }
        }

        // The first four calls refine the verifier, so must come first, and in this order.
        verifyFieldIfSelected(script, v, AddressField.COUNTRY, address.postalCountry, problems, addressFieldsToVerify)
        if (addressFieldsToVerify.contains(AddressField.COUNTRY) && problems.isEmpty()) {
            var countrySubKey = address.postalCountry ?: "ZZ"
            val addressLang = address.languageCode
            if (!addressLang.isNullOrEmpty()) {
                countrySubKey += (LOCALE_DELIMITER + addressLang)
            }
            v = v.refineVerifier(countrySubKey)
            verifyFieldIfSelected(script, v, AddressField.ADMIN_AREA, address.administrativeArea, problems, addressFieldsToVerify)
            if (addressFieldsToVerify.contains(AddressField.ADMIN_AREA) && problems.isEmpty()) {
                v = v.refineVerifier(address.administrativeArea)
                verifyFieldIfSelected(script, v, AddressField.LOCALITY, address.locality, problems, addressFieldsToVerify)
                if (addressFieldsToVerify.contains(AddressField.LOCALITY) && problems.isEmpty()) {
                    v = v.refineVerifier(address.locality)
                    verifyFieldIfSelected(
                        script, v, AddressField.DEPENDENT_LOCALITY, address.dependentLocality, problems, addressFieldsToVerify
                    )
                    if (addressFieldsToVerify.contains(AddressField.DEPENDENT_LOCALITY) && problems.isEmpty()) {
                        v = v.refineVerifier(address.dependentLocality)
                    }
                }
            }
        }

        val street = if (address.addressLines.isEmpty()) null else address.addressLines.joinToString("\n")

        verifyFieldIfSelected(script, v, AddressField.POSTAL_CODE, address.postalCode, problems, addressFieldsToVerify)
        verifyFieldIfSelected(script, v, AddressField.STREET_ADDRESS, street, problems, addressFieldsToVerify)
        verifyFieldIfSelected(script, v, AddressField.SORTING_CODE, address.sortingCode, problems, addressFieldsToVerify)
        verifyFieldIfSelected(script, v, AddressField.ORGANIZATION, address.organization, problems, addressFieldsToVerify)
        verifyFieldIfSelected(script, v, AddressField.RECIPIENT, address.recipient, problems, addressFieldsToVerify)

        postVerify(v, address, problems)
    }

    private fun verifyFieldIfSelected(
        script: ScriptType?,
        verifier: FieldVerifier,
        field: AddressField,
        value: String?,
        problems: AddressProblems,
        addressFieldsToVerify: Set<AddressField>
    ): Boolean {
        if (!addressFieldsToVerify.contains(field)) {
            return true
        }
        return verifyField(script, verifier, field, value, problems)
    }

    protected fun postVerify(verifier: FieldVerifier, address: AddressData, problems: AddressProblems) {
        // Hook for subclasses
    }

    protected fun verifyField(
        script: ScriptType?,
        verifier: FieldVerifier,
        field: AddressField,
        value: String?,
        problems: AddressProblems
    ): Boolean {
        val problemsList = problemMap[field] ?: emptyList()
        for (prob in problemsList) {
            if (!verifier.check(script, prob, field, value, problems)) {
                return false
            }
        }
        return true
    }

    companion object {
        private const val LOCALE_DELIMITER = "--"
    }
}
