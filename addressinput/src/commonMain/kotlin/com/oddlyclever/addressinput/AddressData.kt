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

import com.oddlyclever.addressinput.Util.checkNotNull

class AddressData private constructor(builder: Builder) {

    val postalCountry: String? = builder.fields[AddressField.COUNTRY]
    val administrativeArea: String? = builder.fields[AddressField.ADMIN_AREA]
    val locality: String? = builder.fields[AddressField.LOCALITY]
    val dependentLocality: String? = builder.fields[AddressField.DEPENDENT_LOCALITY]
    val postalCode: String? = builder.fields[AddressField.POSTAL_CODE]
    val sortingCode: String? = builder.fields[AddressField.SORTING_CODE]
    val organization: String? = builder.fields[AddressField.ORGANIZATION]
    val recipient: String? = builder.fields[AddressField.RECIPIENT]
    val landmarkAddressDescriptor: String? = builder.fields[AddressField.LANDMARK_ADDRESS_DESCRIPTOR]
    val landmarkAffix: String? = builder.fields[AddressField.LANDMARK_AFFIX]
    val landmarkName: String? = builder.fields[AddressField.LANDMARK_NAME]
    val addressLines: List<String> = normalizeAddressLines(ArrayList(builder.addressLines)).toList()
    val languageCode: String? = builder.language

    @Deprecated("Use addressLines in preference.", ReplaceWith("addressLines[0]"))
    fun getAddressLine1(): String? = getAddressLine(1)

    @Deprecated("Use addressLines in preference.", ReplaceWith("addressLines[1]"))
    fun getAddressLine2(): String? = getAddressLine(2)

    private fun getAddressLine(lineNumber: Int): String? {
        if (lineNumber < ADDRESS_LINE_COUNT || lineNumber >= addressLines.size) {
            return if (lineNumber <= addressLines.size) addressLines[lineNumber - 1] else null
        }
        val joinedLastLine = StringBuilder(addressLines[lineNumber - 1])
        for (line in addressLines.subList(lineNumber, addressLines.size)) {
            joinedLastLine.append(", ").append(line)
        }
        return javaToString(joinedLastLine)
    }

    @Deprecated("Do not use; scheduled for removal.")
    fun getFieldValue(field: AddressField): String? {
        return getFieldValueSafe(field)
    }

    @Suppress("DEPRECATION")
    fun getFieldValueSafe(field: AddressField): String? {
        return when (field) {
            AddressField.COUNTRY -> postalCountry
            AddressField.ADMIN_AREA -> administrativeArea
            AddressField.LOCALITY -> locality
            AddressField.DEPENDENT_LOCALITY -> dependentLocality
            AddressField.POSTAL_CODE -> postalCode
            AddressField.SORTING_CODE -> sortingCode
            AddressField.ADDRESS_LINE_1 -> getAddressLine1()
            AddressField.ADDRESS_LINE_2 -> getAddressLine2()
            AddressField.ORGANIZATION -> organization
            AddressField.RECIPIENT -> recipient
            AddressField.LANDMARK_ADDRESS_DESCRIPTOR -> landmarkAddressDescriptor
            AddressField.LANDMARK_AFFIX -> landmarkAffix
            AddressField.LANDMARK_NAME -> landmarkName
            else -> throw IllegalArgumentException("multi-value fields not supported: $field")
        }
    }

    override fun toString(): String {
        val output = StringBuilder("(AddressData: ")
        output.append("POSTAL_COUNTRY=").append(postalCountry).append("; ")
        output.append("LANGUAGE=").append(languageCode).append("; ")
        for (line in addressLines) {
            output.append(line).append("; ")
        }
        output.append("ADMIN_AREA=").append(administrativeArea).append("; ")
        output.append("LOCALITY=").append(locality).append("; ")
        output.append("DEPENDENT_LOCALITY=").append(dependentLocality).append("; ")
        output.append("POSTAL_CODE=").append(postalCode).append("; ")
        output.append("SORTING_CODE=").append(sortingCode).append("; ")
        output.append("ORGANIZATION=").append(organization).append("; ")
        output.append("RECIPIENT=").append(recipient).append("; ")
        output.append("LANDMARK_ADDRESS_DESCRIPTOR=").append(landmarkAddressDescriptor).append("; ")
        output.append("LANDMARK_AFFIX=").append(landmarkAffix).append("; ")
        output.append("LANDMARK_NAME=").append(landmarkName).append(")")
        return javaToString(output)
    }

    private fun javaToString(sb: StringBuilder): String {
        return sb.toString()
    }

    override fun equals(other: Any?): Boolean {
        if (other === this) return true
        if (other !is AddressData) return false

        return postalCountry == other.postalCountry &&
                addressLines == other.addressLines &&
                administrativeArea == other.administrativeArea &&
                locality == other.locality &&
                dependentLocality == other.dependentLocality &&
                postalCode == other.postalCode &&
                sortingCode == other.sortingCode &&
                organization == other.organization &&
                recipient == other.recipient &&
                languageCode == other.languageCode &&
                landmarkAddressDescriptor == other.landmarkAddressDescriptor &&
                landmarkAffix == other.landmarkAffix &&
                landmarkName == other.landmarkName
    }

    override fun hashCode(): Int {
        var result = 17
        val fields = arrayOf(
            postalCountry,
            administrativeArea,
            locality,
            dependentLocality,
            postalCode,
            sortingCode,
            organization,
            recipient,
            languageCode,
            landmarkAddressDescriptor,
            landmarkAffix,
            landmarkName
        )
        for (field in fields) {
            result = 31 * result + (field?.hashCode() ?: 0)
        }
        result = 31 * result + addressLines.hashCode()
        return result
    }

    class Builder {
        internal val fields = mutableMapOf<AddressField, String>()
        internal val addressLines = mutableListOf<String>()
        internal var language: String? = null

        fun setCountry(regionCode: String): Builder {
            return setField(AddressField.COUNTRY, checkNotNull(regionCode))
        }

        fun setAdminArea(adminAreaName: String?): Builder {
            return setField(AddressField.ADMIN_AREA, adminAreaName)
        }

        fun setLocality(locality: String?): Builder {
            return setField(AddressField.LOCALITY, locality)
        }

        fun setDependentLocality(dependentLocality: String?): Builder {
            return setField(AddressField.DEPENDENT_LOCALITY, dependentLocality)
        }

        fun setPostalCode(postalCode: String?): Builder {
            return setField(AddressField.POSTAL_CODE, postalCode)
        }

        fun setSortingCode(sortingCode: String?): Builder {
            return setField(AddressField.SORTING_CODE, sortingCode)
        }

        fun setLanguageCode(languageCode: String?): Builder {
            this.language = languageCode
            return this
        }

        fun setAddressLines(lines: Iterable<String?>): Builder {
            addressLines.clear()
            for (line in lines) {
                if (line != null) {
                    addressLines.add(line)
                }
            }
            return this
        }

        fun addAddressLine(value: String): Builder {
            addressLines.add(value)
            return this
        }

        fun setAddress(value: String): Builder {
            addressLines.clear()
            addressLines.add(value)
            normalizeAddressLines(addressLines)
            return this
        }

        fun set(data: AddressData): Builder {
            fields.clear()
            data.postalCountry?.let { fields[AddressField.COUNTRY] = it }
            data.administrativeArea?.let { fields[AddressField.ADMIN_AREA] = it }
            data.locality?.let { fields[AddressField.LOCALITY] = it }
            data.dependentLocality?.let { fields[AddressField.DEPENDENT_LOCALITY] = it }
            data.postalCode?.let { fields[AddressField.POSTAL_CODE] = it }
            data.sortingCode?.let { fields[AddressField.SORTING_CODE] = it }
            data.organization?.let { fields[AddressField.ORGANIZATION] = it }
            data.recipient?.let { fields[AddressField.RECIPIENT] = it }
            data.landmarkAddressDescriptor?.let { fields[AddressField.LANDMARK_ADDRESS_DESCRIPTOR] = it }
            data.landmarkAffix?.let { fields[AddressField.LANDMARK_AFFIX] = it }
            data.landmarkName?.let { fields[AddressField.LANDMARK_NAME] = it }
            addressLines.clear()
            addressLines.addAll(data.addressLines)
            setLanguageCode(data.languageCode)
            return this
        }

        @Deprecated("Use setAddressLines instead.")
        fun setAddressLine1(value: String?): Builder {
            return setAddressLine(1, value)
        }

        @Deprecated("Use setAddressLines instead.")
        fun setAddressLine2(value: String?): Builder {
            return setAddressLine(2, value)
        }

        fun setOrganization(organization: String?): Builder {
            return setField(AddressField.ORGANIZATION, organization)
        }

        fun setRecipient(recipient: String?): Builder {
            return setField(AddressField.RECIPIENT, recipient)
        }

        fun setLandmarkAddressDescriptor(landmarkAddressDescriptor: String?): Builder {
            return setField(AddressField.LANDMARK_ADDRESS_DESCRIPTOR, landmarkAddressDescriptor)
        }

        fun setLandmarkAffix(landmarkAffix: String?): Builder {
            return setField(AddressField.LANDMARK_AFFIX, landmarkAffix)
        }

        fun setLandmarkName(landmarkName: String?): Builder {
            return setField(AddressField.LANDMARK_NAME, landmarkName)
        }

        @Deprecated("Do not use; scheduled for removal.")
        fun set(field: AddressField, value: String?): Builder {
            return setField(field, value)
        }

        @Suppress("DEPRECATION")
        fun setField(field: AddressField, value: String?): Builder {
            if (SINGLE_VALUE_FIELDS.contains(field)) {
                val trimmed = Util.trimToNull(value)
                if (trimmed == null) {
                    fields.remove(field)
                } else {
                    fields[field] = trimmed
                }
            } else if (field == AddressField.STREET_ADDRESS) {
                if (value == null) {
                    addressLines.clear()
                } else {
                    setAddress(value)
                }
            } else {
                val lineNum = ADDRESS_LINE_FIELDS.indexOf(field) + 1
                if (lineNum > 0) {
                    setAddressLine(lineNum, value)
                }
            }
            return this
        }

        private fun setAddressLine(lineNum: Int, value: String?): Builder {
            if (Util.trimToNull(value) == null) {
                if (lineNum < addressLines.size) {
                    addressLines[lineNum - 1] = ""
                } else if (lineNum == addressLines.size) {
                    addressLines.removeAt(lineNum - 1)
                    while (addressLines.isNotEmpty() && Util.trimToNull(addressLines.last()) == null) {
                        addressLines.removeAt(addressLines.size - 1)
                    }
                }
            } else {
                while (addressLines.size < lineNum) {
                    addressLines.add("")
                }
                addressLines[lineNum - 1] = value!!
            }
            return this
        }

        fun build(): AddressData {
            return AddressData(this)
        }
    }

    companion object {
        @Suppress("DEPRECATION")
        private val ADDRESS_LINE_FIELDS = listOf(AddressField.ADDRESS_LINE_1, AddressField.ADDRESS_LINE_2)
        private val ADDRESS_LINE_COUNT = ADDRESS_LINE_FIELDS.size
        @Suppress("DEPRECATION")
        private val SINGLE_VALUE_FIELDS: Set<AddressField> = AddressField.values().filter {
            it != AddressField.STREET_ADDRESS && it !in ADDRESS_LINE_FIELDS
        }.toSet()

        fun builder(): Builder = Builder()
        fun builder(address: AddressData): Builder = builder().set(address)

        private fun normalizeAddressLines(lines: MutableList<String>): MutableList<String> {
            var index = 0
            while (index < lines.size) {
                val line = lines.removeAt(index)
                if (line.contains("\n")) {
                    for (splitLine in line.split("\n")) {
                        index = maybeAddTrimmedLine(splitLine, lines, index)
                    }
                } else {
                    index = maybeAddTrimmedLine(line, lines, index)
                }
            }
            return lines
        }

        private fun maybeAddTrimmedLine(line: String?, lines: MutableList<String>, index: Int): Int {
            val trimmed = Util.trimToNull(line)
            var newIndex = index
            if (trimmed != null) {
                lines.add(newIndex++, trimmed)
            }
            return newIndex
        }
    }
}
