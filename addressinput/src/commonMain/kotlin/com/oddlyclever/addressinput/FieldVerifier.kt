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

class FieldVerifier {
    var id: String? = null
    private val dataSource: DataSource
    private val useRegionDataConstants: Boolean

    internal var possiblyUsedFields = mutableSetOf<AddressField>()
    internal var required = mutableSetOf<AddressField>()
    private var candidateValues: Map<String, String>? = null

    internal var keys: Array<String>? = null
    private var latinNames: Array<String>? = null
    private var localNames: Array<String>? = null

    private var format: Regex? = null
    private var match: Regex? = null

    constructor(dataSource: DataSource) : this(dataSource, true)

    constructor(dataSource: DataSource, useRegionDataConstants: Boolean) {
        this.dataSource = dataSource
        this.useRegionDataConstants = useRegionDataConstants
        populateRootVerifier()
    }

    internal constructor(parent: FieldVerifier, nodeData: AddressVerificationNodeData?) {
        possiblyUsedFields = parent.possiblyUsedFields.toMutableSet()
        required = parent.required.toMutableSet()
        dataSource = parent.dataSource
        useRegionDataConstants = parent.useRegionDataConstants
        format = parent.format
        match = parent.match
        populate(nodeData)
        candidateValues = Util.buildNameToKeyMap(keys, localNames, latinNames)
    }

    private fun populateRootVerifier() {
        id = ROOT_ID
        val rootNode = dataSource.getDefaultData("data")
        val countries = rootNode[AddressDataKey.COUNTRIES]
        if (countries != null) {
            keys = countries.split(LIST_DELIMITER).toTypedArray()
        }
        candidateValues = Util.buildNameToKeyMap(keys, null, null)

        possiblyUsedFields = mutableSetOf()
        required = mutableSetOf()
        populatePossibleAndRequired("ZZ")
    }

    private fun populate(nodeData: AddressVerificationNodeData?) {
        if (nodeData == null) return

        val nodeId = nodeData[AddressDataKey.ID]
        if (nodeId != null) {
            id = nodeId
        }
        val subKeys = nodeData[AddressDataKey.SUB_KEYS]
        if (subKeys != null) {
            keys = subKeys.split(LIST_DELIMITER).toTypedArray()
        }
        val subLnames = nodeData[AddressDataKey.SUB_LNAMES]
        if (subLnames != null) {
            latinNames = subLnames.split(LIST_DELIMITER).toTypedArray()
        }
        val subNames = nodeData[AddressDataKey.SUB_NAMES]
        if (subNames != null) {
            localNames = subNames.split(LIST_DELIMITER).toTypedArray()
        }
        val xzip = nodeData[AddressDataKey.XZIP]
        if (xzip != null) {
            format = Regex(xzip, RegexOption.IGNORE_CASE)
        }
        val zip = nodeData[AddressDataKey.ZIP]
        if (zip != null) {
            if (isCountryKey()) {
                format = Regex(zip, RegexOption.IGNORE_CASE)
            } else {
                match = Regex(zip, RegexOption.IGNORE_CASE)
            }
        }
        if (keys != null && localNames == null && latinNames != null && keys!!.size == latinNames!!.size) {
            localNames = keys
        }
        if (isCountryKey()) {
            val cleanId = id ?: "ZZ"
            populatePossibleAndRequired(getRegionCodeFromKey(cleanId))
        }
    }

    private fun getRegionCodeFromKey(hierarchyKey: String): String {
        val parts = hierarchyKey.split(KEY_NODE_DELIMITER)
        if (parts.size == 1) {
            return "ZZ"
        }
        return parts[1].split(LOCALE_DELIMITER)[0]
    }

    private fun getAcceptableAlternateLanguages(regionCode: String): Set<String> {
        val countryNode = getCountryNode(regionCode)
        val languages = countryNode[AddressDataKey.LANGUAGES]
        val defaultLanguage = countryNode[AddressDataKey.LANG]
        val alternateLanguages = mutableSetOf<String>()
        if (languages != null && defaultLanguage != null) {
            val languagesArray = languages.split(LIST_DELIMITER)
            for (lang in languagesArray) {
                if (lang != defaultLanguage) {
                    alternateLanguages.add(lang)
                }
            }
        }
        return alternateLanguages
    }

    private fun getCountryNode(regionCode: String): AddressVerificationNodeData {
        val lookupKey = LookupKey.Builder(LookupKey.KeyType.DATA)
            .setAddressData(AddressData.builder().setCountry(regionCode).build())
            .build()
        return dataSource.getDefaultData(lookupKey.toString())
    }

    private fun populatePossibleAndRequired(regionCode: String) {
        if (!useRegionDataConstants) {
            val countryNode = getCountryNode(regionCode)
            val defaultNode = getCountryNode("ZZ")

            var formatString = countryNode[AddressDataKey.FMT]
            if (formatString == null) {
                formatString = defaultNode[AddressDataKey.FMT]
            }
            if (formatString != null) {
                val possible = FORMAT_INTERPRETER.getAddressFieldOrder(formatString, regionCode)
                possiblyUsedFields.addAll(convertAddressFieldsToPossiblyUsedSet(possible))
            }
            var requireString = countryNode[AddressDataKey.REQUIRE]
            if (requireString == null) {
                requireString = defaultNode[AddressDataKey.REQUIRE]
            }
            if (requireString != null) {
                required.addAll(FormatInterpreter.getRequiredFields(requireString, regionCode))
            }
            return
        }

        val possible = FORMAT_INTERPRETER.getAddressFieldOrder(ScriptType.LOCAL, regionCode) // privacy-check: allow
        possiblyUsedFields = convertAddressFieldsToPossiblyUsedSet(possible).toMutableSet()
        required = FormatInterpreter.getRequiredFields(regionCode).toMutableSet()
    }

    suspend fun refineVerifier(sublevel: String?): FieldVerifier {
        val cleanSublevel = Util.trimToNull(sublevel)
        if (cleanSublevel == null || id == null) {
            return FieldVerifier(this, null)
        }

        val parts = cleanSublevel.split(LOCALE_DELIMITER)
        if (parts.isEmpty()) {
            return FieldVerifier(this, null)
        }

        // Below the countries, only a place that the data lists has data of its own. Asking for anything else would send the
        // service whatever a person is typing, a letter at a time, for nothing.
        if (id != ROOT_ID && candidateValues?.containsKey(parts[0].lowercase()) != true) {
            return FieldVerifier(this, null)
        }

        var currentFullKey = id + KEY_NODE_DELIMITER + parts[0]

        if (parts.size > 1) {
            val regionCode = getRegionCodeFromKey(currentFullKey)
            if (getAcceptableAlternateLanguages(regionCode).contains(parts[1])) {
                currentFullKey = currentFullKey + LOCALE_DELIMITER + parts[1]
            }
        }

        currentFullKey = LookupKey.Builder(currentFullKey).build().toString()
        var nodeData = dataSource.get(currentFullKey)
        if (nodeData != null) {
            return FieldVerifier(this, nodeData)
        }

        val lNames = latinNames
        if (lNames == null) {
            return FieldVerifier(this, null)
        }
        for (n in lNames.indices) {
            if (lNames[n].equals(cleanSublevel, ignoreCase = true)) {
                val cleanKeys = keys
                if (cleanKeys != null && n < cleanKeys.size) {
                    currentFullKey = LookupKey.Builder(id + KEY_NODE_DELIMITER + cleanKeys[n]).build().toString()
                    nodeData = dataSource.get(currentFullKey)
                    if (nodeData != null) {
                        return FieldVerifier(this, nodeData)
                    }
                }

                val cLocalNames = localNames
                if (cLocalNames != null && n < cLocalNames.size) {
                    currentFullKey = LookupKey.Builder(id + KEY_NODE_DELIMITER + cLocalNames[n]).build().toString()
                    nodeData = dataSource.get(currentFullKey)
                    if (nodeData != null) {
                        return FieldVerifier(this, nodeData)
                    }
                }
            }
        }
        return FieldVerifier(this, null)
    }

    override fun toString(): String {
        return id ?: ""
    }

    fun check(
        script: ScriptType?,
        problem: AddressProblemType,
        field: AddressField,
        value: String?,
        problems: AddressProblems
    ): Boolean {
        var problemFound = false
        val trimmedValue = Util.trimToNull(value)

        when (problem) {
            AddressProblemType.UNEXPECTED_FIELD -> {
                if (trimmedValue != null && !possiblyUsedFields.contains(field)) {
                    problemFound = true
                }
            }
            AddressProblemType.MISSING_REQUIRED_FIELD -> {
                if (required.contains(field) && trimmedValue == null) {
                    problemFound = true
                }
            }
            AddressProblemType.UNKNOWN_VALUE -> {
                if (trimmedValue != null) {
                    problemFound = !isKnownInScript(script, trimmedValue)
                }
            }
            AddressProblemType.INVALID_FORMAT -> {
                val fmt = format
                if (trimmedValue != null && fmt != null && !fmt.matches(trimmedValue)) {
                    problemFound = true
                }
            }
            AddressProblemType.MISMATCHING_VALUE -> {
                val m = match
                if (trimmedValue != null && m != null && !m.containsMatchIn(trimmedValue)) {
                    // lookingAt in Java matches from the beginning (prefix match).
                    // We can use a regex starting with ^ to anchor it or check if it matches at start.
                    val startMatch = m.find(trimmedValue)
                    if (startMatch == null || startMatch.range.first != 0) {
                        problemFound = true
                    }
                }
            }
        }

        if (problemFound) {
            problems.add(field, problem)
        }
        return !problemFound
    }

    private fun isKnownInScript(script: ScriptType?, value: String): Boolean {
        val trimmedValue = Util.trimToNull(value) ?: return true
        if (script == null) {
            val cValues = candidateValues
            return cValues == null || cValues.containsKey(trimmedValue.lowercase())
        }

        val namesToConsider = if (script == ScriptType.LATIN) latinNames else localNames
        val candidates = mutableSetOf<String>()
        if (namesToConsider != null) {
            for (name in namesToConsider) {
                candidates.add(name.lowercase())
            }
        }
        val cleanKeys = keys
        if (cleanKeys != null) {
            for (name in cleanKeys) {
                candidates.add(name.lowercase())
            }
        }

        if (candidates.isEmpty()) {
            return true
        }

        return candidates.contains(trimmedValue.lowercase())
    }

    @Suppress("DEPRECATION")
    private fun convertAddressFieldsToPossiblyUsedSet(fields: List<AddressField>): Set<AddressField> {
        val result = mutableSetOf(AddressField.COUNTRY)
        for (field in fields) {
            if (field == AddressField.ADDRESS_LINE_1 || field == AddressField.ADDRESS_LINE_2) {
                result.add(AddressField.STREET_ADDRESS)
            } else {
                result.add(field)
            }
        }
        return result
    }

    private fun isCountryKey(): Boolean {
        val cleanId = id ?: return false
        return cleanId.split(KEY_NODE_DELIMITER).size == 2
    }

    companion object {
        private const val ROOT_ID = "data"
        private const val LOCALE_DELIMITER = "--"
        private const val LIST_DELIMITER = "~"
        private const val KEY_NODE_DELIMITER = "/"

        private val FORMAT_INTERPRETER = FormatInterpreter(FormOptions().createSnapshot())
    }
}
