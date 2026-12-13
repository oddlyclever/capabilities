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

import com.oddlyclever.addressinput.AddressField.WidthType
import com.oddlyclever.addressinput.LookupKey.ScriptType

class FormatInterpreter(private val formOptions: FormOptions.Snapshot) {

    fun getAddressFieldOrder(scriptType: ScriptType, regionCode: String): List<AddressField> {
        val formatString = getFormatString(scriptType, regionCode)
        return getAddressFieldOrder(formatString, regionCode)
    }

    @Suppress("DEPRECATION")
    fun getAddressFieldOrder(formatString: String, regionCode: String): List<AddressField> {
        val visibleFields = mutableSetOf<AddressField>()
        val fieldOrder = mutableListOf<AddressField>()

        for (substring in getFormatSubstrings(formatString)) {
            // A field is a percent sign and one character. Not a regular expression: JavaScript refuses the inline flag for "any".
            if (substring.length != 2 || substring[0] != '%' || substring == NEW_LINE) {
                continue
            }
            val field = getFieldForFormatSubstring(substring)
            if (visibleFields.add(field)) {
                fieldOrder.add(field)
            }
        }
        applyFieldOrderOverrides(regionCode, fieldOrder)

        for (n in fieldOrder.indices) {
            if (fieldOrder[n] == AddressField.STREET_ADDRESS) {
                fieldOrder[n] = AddressField.ADDRESS_LINE_1
                fieldOrder.add(n + 1, AddressField.ADDRESS_LINE_2)
                break
            }
        }
        return fieldOrder.toList()
    }

    private fun applyFieldOrderOverrides(regionCode: String, fieldOrder: MutableList<AddressField>) {
        var customFieldOrder = formOptions.getCustomFieldOrder(regionCode) ?: return

        val nonVisibleCustomFields = customFieldOrder.toMutableSet()
        nonVisibleCustomFields.removeAll(fieldOrder.toSet())
        if (nonVisibleCustomFields.isNotEmpty()) {
            customFieldOrder = customFieldOrder.toMutableList().apply { removeAll(nonVisibleCustomFields) }
        }

        var customIdx = 0
        for (fieldIdx in fieldOrder.indices) {
            if (customFieldOrder.contains(fieldOrder[fieldIdx])) {
                fieldOrder[fieldIdx] = customFieldOrder[customIdx++]
            }
        }
    }

    fun getEnvelopeAddress(address: AddressData): List<String> {
        val regionCode = address.postalCountry ?: "ZZ"
        val lc = address.languageCode
        var scriptType = ScriptType.LOCAL // privacy-check: allow
        if (lc != null) {
            scriptType = if (Util.isExplicitLatinScript(lc)) ScriptType.LATIN else ScriptType.LOCAL // privacy-check: allow
        }

        val prunedFormat = mutableListOf<String>()
        val formatString = getFormatString(scriptType, regionCode)
        val formatSubstrings = getFormatSubstrings(formatString)

        for (i in formatSubstrings.indices) {
            val formatSubstring = formatSubstrings[i]
            if (formatSubstring == NEW_LINE) {
                prunedFormat.add(NEW_LINE)
            } else if (formatSubstringRepresentsField(formatSubstring)) {
                if (addressHasValueForField(address, getFieldForFormatSubstring(formatSubstring))) {
                    prunedFormat.add(formatSubstring)
                }
            } else {
                val nextIsNewline = i == formatSubstrings.size - 1 || formatSubstrings[i + 1] == NEW_LINE
                val nextHasValue = i < formatSubstrings.size - 1 &&
                        formatSubstringRepresentsField(formatSubstrings[i + 1]) &&
                        addressHasValueForField(address, getFieldForFormatSubstring(formatSubstrings[i + 1]))

                val prevIsField = i > 0 && formatSubstringRepresentsField(formatSubstrings[i - 1])
                val prevWasAdded = prunedFormat.isNotEmpty() && formatSubstringRepresentsField(prunedFormat.last())

                if ((nextIsNewline || nextHasValue) && (!prevIsField || prevWasAdded)) {
                    prunedFormat.add(formatSubstring)
                }
            }
        }

        val lines = mutableListOf<String>()
        val currentLine = StringBuilder()
        for (formatSubstring in prunedFormat) {
            if (formatSubstring == NEW_LINE) {
                if (currentLine.isNotEmpty()) {
                    lines.add(currentLine.toString())
                    currentLine.setLength(0)
                }
            } else if (formatSubstringRepresentsField(formatSubstring)) {
                val field = getFieldForFormatSubstring(formatSubstring)
                when (field) {
                    AddressField.STREET_ADDRESS -> {
                        val addressLines = address.addressLines
                        if (addressLines.isNotEmpty()) {
                            currentLine.append(addressLines[0])
                            if (addressLines.size > 1) {
                                lines.add(currentLine.toString())
                                currentLine.setLength(0)
                                lines.addAll(addressLines.subList(1, addressLines.size))
                            }
                        }
                    }
                    AddressField.COUNTRY -> {
                        // Country name treated separately in envelopes
                    }
                    AddressField.ADMIN_AREA -> currentLine.append(address.administrativeArea ?: "")
                    AddressField.LOCALITY -> currentLine.append(address.locality ?: "")
                    AddressField.DEPENDENT_LOCALITY -> currentLine.append(address.dependentLocality ?: "")
                    AddressField.RECIPIENT -> currentLine.append(address.recipient ?: "")
                    AddressField.ORGANIZATION -> currentLine.append(address.organization ?: "")
                    AddressField.POSTAL_CODE -> currentLine.append(address.postalCode ?: "")
                    AddressField.SORTING_CODE -> currentLine.append(address.sortingCode ?: "")
                    else -> {}
                }
            } else {
                currentLine.append(formatSubstring)
            }
        }
        if (currentLine.isNotEmpty()) {
            lines.add(currentLine.toString())
        }
        return lines
    }

    private fun getFormatSubstrings(formatString: String): List<String> {
        val parts = mutableListOf<String>()
        var escaped = false
        val currentLiteral = StringBuilder()

        for (c in formatString.toCharArray()) {
            if (escaped) {
                escaped = false
                parts.add("%$c")
            } else if (c == '%') {
                if (currentLiteral.isNotEmpty()) {
                    parts.add(currentLiteral.toString())
                    currentLiteral.setLength(0)
                }
                escaped = true
            } else {
                currentLiteral.append(c)
            }
        }
        if (currentLiteral.isNotEmpty()) {
            parts.add(currentLiteral.toString())
        }
        return parts
    }

    companion object {
        private const val NEW_LINE = "%n"

        private fun formatSubstringRepresentsField(formatSubstring: String): Boolean {
            return formatSubstring != NEW_LINE && formatSubstring.startsWith("%")
        }

        private fun getFieldForFormatSubstring(formatSubstring: String): AddressField {
            return AddressField.of(formatSubstring[1])
        }

        private fun addressHasValueForField(address: AddressData, field: AddressField): Boolean {
            return if (field == AddressField.STREET_ADDRESS) {
                address.addressLines.isNotEmpty()
            } else {
                val value = address.getFieldValueSafe(field)
                !value.isNullOrEmpty()
            }
        }

        fun getRequiredFields(regionCode: String): Set<AddressField> {
            val requireString = getRequiredString(regionCode)
            return getRequiredFields(requireString, regionCode)
        }

        fun getRequiredFields(requireString: String, regionCode: String): Set<AddressField> {
            val required = mutableSetOf(AddressField.COUNTRY)
            for (c in requireString.toCharArray()) {
                required.add(AddressField.of(c))
            }
            return required
        }

        private fun getRequiredString(regionCode: String): String {
            var required = getJsonValue(regionCode, AddressDataKey.REQUIRE)
            if (required == null) {
                required = getJsonValue("ZZ", AddressDataKey.REQUIRE)
            }
            return required ?: ""
        }

        fun getWidthTypeForRegion(field: AddressField, regionCode: String): WidthType {
            val width = getWidthOverride(field, regionCode)
            return width ?: field.getDefaultWidthType()
        }

        fun getWidthOverride(field: AddressField, regionCode: String): WidthType? {
            return getWidthOverride(field, regionCode, RegionDataConstants.getCountryFormatMap())
        }

        fun getWidthOverride(
            field: AddressField,
            regionCode: String,
            regionDataMap: Map<String, String>
        ): WidthType? {
            val overridesString = getJsonValue(regionCode, AddressDataKey.WIDTH_OVERRIDES, regionDataMap)
            if (overridesString.isNullOrEmpty()) {
                return null
            }

            var pos = 0
            while (pos != -1) {
                val keyStartIndex = pos + 1
                val valueStartIndex = overridesString.indexOf(':', keyStartIndex + 1) + 1
                if (valueStartIndex == 0 || valueStartIndex == overridesString.length) {
                    return null
                }
                pos = overridesString.indexOf('%', valueStartIndex + 1)
                if (valueStartIndex != keyStartIndex + 2 || overridesString[keyStartIndex] != field.getChar()) {
                    continue
                }
                val endLimit = if (pos != -1) pos else overridesString.length
                val valueLength = endLimit - valueStartIndex
                if (valueLength != 1) {
                    return null
                }
                return WidthType.of(overridesString[valueStartIndex])
            }
            return null
        }

        private fun getFormatString(scriptType: ScriptType, regionCode: String): String {
            var format = if (scriptType == ScriptType.LOCAL) { // privacy-check: allow
                getJsonValue(regionCode, AddressDataKey.FMT)
            } else {
                getJsonValue(regionCode, AddressDataKey.LFMT)
            }
            if (format == null) {
                format = getJsonValue("ZZ", AddressDataKey.FMT)
            }
            return format ?: ""
        }

        fun getJsonValue(regionCode: String, key: AddressDataKey): String? {
            return getJsonValue(regionCode, key, RegionDataConstants.getCountryFormatMap())
        }

        fun getJsonValue(
            regionCode: String,
            key: AddressDataKey,
            regionDataMap: Map<String, String>
        ): String? {
            var jsonString = regionDataMap[regionCode]
            if (jsonString == null) {
                if (regionCode == "CQ") {
                    jsonString = regionDataMap["GG"]
                }
                if (jsonString == null) {
                    return null
                }
            }
            try {
                val jsoMap = JsoMap.buildJsoMap(jsonString)
                val cleanKey = key.name.lowercase()
                if (!jsoMap.containsKey(cleanKey)) {
                    return null
                }
                return jsoMap[cleanKey]
            } catch (e: Exception) {
                throw RuntimeException("Invalid json for region code $regionCode: $jsonString", e)
            }
        }
    }
}
