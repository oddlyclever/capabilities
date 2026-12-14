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

class LookupKey private constructor(builder: Builder) {
    enum class KeyType {
        DATA,
        EXAMPLES
    }

    enum class ScriptType {
        LATIN,
        LOCAL
    }

    val keyType: KeyType = builder.keyType
    val scriptType: ScriptType = builder.script
    private val nodes: Map<AddressField, String> = builder.nodes.toMap()
    val languageCode: String? = builder.languageCode
    val keyString: String = createKeyString()

    fun getKeyForUpperLevelField(field: AddressField): LookupKey? {
        if (keyType != KeyType.DATA) {
            throw RuntimeException("Only support getting parent keys for the data key type.")
        }
        val newKeyBuilder = Builder(this)

        var removeNode = false
        var fieldInHierarchy = false
        for (hierarchyField in HIERARCHY) {
            if (removeNode) {
                newKeyBuilder.nodes.remove(hierarchyField)
            }
            if (hierarchyField == field) {
                if (!newKeyBuilder.nodes.containsKey(hierarchyField)) {
                    return null
                }
                removeNode = true
                fieldInHierarchy = true
            }
        }

        if (!fieldInHierarchy) {
            return null
        }

        newKeyBuilder.languageCode = languageCode
        newKeyBuilder.script = scriptType

        return newKeyBuilder.build()
    }

    fun getValueForUpperLevelField(field: AddressField): String {
        return nodes[field] ?: ""
    }

    fun getParentKey(): LookupKey? {
        if (keyType != KeyType.DATA) {
            throw RuntimeException("Only support getting parent keys for the data key type.")
        }
        if (!nodes.containsKey(AddressField.COUNTRY)) {
            return null
        }

        val parentKeyBuilder = Builder(this)
        var mostGranularField = AddressField.COUNTRY

        for (hierarchyField in HIERARCHY) {
            if (!nodes.containsKey(hierarchyField)) {
                break
            }
            mostGranularField = hierarchyField
        }
        parentKeyBuilder.nodes.remove(mostGranularField)
        return parentKeyBuilder.build()
    }

    private fun createKeyString(): String {
        val keyBuilder = StringBuilder(keyType.name.lowercase())

        if (keyType == KeyType.DATA) {
            for (field in HIERARCHY) {
                val nodeValue = nodes[field] ?: break
                keyBuilder.append(SLASH_DELIM).append(nodeValue)
            }
            if (languageCode != null && nodes.isNotEmpty()) {
                keyBuilder.append(DASH_DELIM).append(languageCode)
            }
        } else {
            val country = nodes[AddressField.COUNTRY]
            if (country != null) {
                keyBuilder.append(SLASH_DELIM)
                    .append(country)
                    .append(SLASH_DELIM)
                    .append(scriptType.name.lowercase())
                    .append(SLASH_DELIM)
                    .append(DEFAULT_LANGUAGE)
            }
        }

        return keyBuilder.toString()
    }

    override fun toString(): String {
        return keyString
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || this::class != other::class) return false
        return (other as LookupKey).keyString == keyString
    }

    override fun hashCode(): Int {
        return keyString.hashCode()
    }

    class Builder {
        internal var keyType: KeyType
        internal var script: ScriptType = ScriptType.LOCAL // privacy-check: allow
        internal val nodes = mutableMapOf<AddressField, String>()
        internal var languageCode: String? = null

        constructor(keyType: KeyType) {
            this.keyType = keyType
        }

        constructor(oldKey: LookupKey) {
            this.keyType = oldKey.keyType
            this.script = oldKey.scriptType
            this.languageCode = oldKey.languageCode
            for (field in HIERARCHY) {
                val value = oldKey.nodes[field] ?: break
                this.nodes[field] = value
            }
        }

        constructor(keyString: String) {
            val parts = keyString.split(SLASH_DELIM).toMutableList()

            if (parts[0] != KeyType.DATA.name.lowercase() && parts[0] != KeyType.EXAMPLES.name.lowercase()) {
                throw RuntimeException("Wrong key type: ${parts[0]}")
            }
            if (parts.size > HIERARCHY.size + 1) {
                val extraParts = parts.subList(HIERARCHY.size + 1, parts.size)
                val baseParts = parts.subList(0, HIERARCHY.size + 1).toMutableList()
                var dependentLocality = baseParts[4]
                for (element in extraParts) {
                    dependentLocality += SLASH_DELIM + element
                }
                baseParts[4] = dependentLocality
                parts.clear()
                parts.addAll(baseParts)
            }

            if (parts[0] == "data") {
                keyType = KeyType.DATA
                for (i in 1 until parts.size) {
                    var substr = Util.trimToNull(parts[i]) ?: break
                    if (substr.contains(DASH_DELIM)) {
                        val s = substr.split(DASH_DELIM)
                        if (s.size != 2) {
                            throw RuntimeException("Wrong format: Substring should be <last node value>--<language code>")
                        }
                        substr = s[0]
                        languageCode = s[1]
                    }
                    this.nodes[HIERARCHY[i - 1]] = substr
                }
            } else if (parts[0] == "examples") {
                keyType = KeyType.EXAMPLES
                if (parts.size > 1) {
                    this.nodes[AddressField.COUNTRY] = parts[1]
                }
                if (parts.size > 2) {
                    val scriptStr = parts[2]
                    this.script = when (scriptStr) {
                        "local" -> ScriptType.LOCAL // privacy-check: allow
                        "latin" -> ScriptType.LATIN
                        else -> throw RuntimeException("Script type has to be either latin or local.")
                    }
                }
                if (parts.size > 3 && parts[3] != DEFAULT_LANGUAGE) {
                    languageCode = parts[3]
                }
            } else {
                throw RuntimeException("Invalid keyString: $keyString")
            }
        }

        fun setLanguageCode(languageCode: String?): Builder {
            this.languageCode = languageCode
            return this
        }

        fun setAddressData(data: AddressData): Builder {
            languageCode = data.languageCode
            if (languageCode != null) {
                if (Util.isExplicitLatinScript(languageCode!!)) {
                    script = ScriptType.LATIN
                }
            }

            val country = data.postalCountry ?: return this
            this.nodes[AddressField.COUNTRY] = country

            val admin = data.administrativeArea ?: return this
            this.nodes[AddressField.ADMIN_AREA] = admin

            val locality = data.locality ?: return this
            this.nodes[AddressField.LOCALITY] = locality

            val depLocality = data.dependentLocality ?: return this
            this.nodes[AddressField.DEPENDENT_LOCALITY] = depLocality
            return this
        }

        fun build(): LookupKey {
            return LookupKey(this)
        }
    }

    companion object {
        private val HIERARCHY = arrayOf(
            AddressField.COUNTRY,
            AddressField.ADMIN_AREA,
            AddressField.LOCALITY,
            AddressField.DEPENDENT_LOCALITY
        )

        private const val SLASH_DELIM = "/"
        private const val DASH_DELIM = "--"
        private const val DEFAULT_LANGUAGE = "_default"

        fun hasValidKeyPrefix(key: String): Boolean {
            for (type in KeyType.values()) {
                if (key.startsWith(type.name.lowercase())) {
                    return true
                }
            }
            return false
        }
    }
}
