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

import kotlin.text.Regex

object Util {
    private const val LATIN_SCRIPT = "LATN"

    private val nonLatinLocalLanguageCountries = mapOf(
        "AE" to "ar",
        "AM" to "hy",
        "CN" to "zh",
        "EG" to "ar",
        "HK" to "zh",
        "JP" to "ja",
        "KP" to "ko",
        "KR" to "ko",
        "MO" to "zh",
        "RU" to "ru",
        "TH" to "th",
        "TW" to "zh",
        "UA" to "uk",
        "VN" to "vi"
    )

    fun isExplicitLatinScript(languageCode: String): Boolean {
        val uppercaseLang = languageCode.uppercase()
        val languageCodeRegex = Regex("\\w{2,3}[-_](\\w{4})")
        val match = languageCodeRegex.find(uppercaseLang)
        if (match != null) {
            val script = match.groupValues[1]
            if (script == LATIN_SCRIPT) {
                return true
            }
        }
        return false
    }

    fun getLanguageSubtag(languageCode: String): String {
        val languageCodeRegex = Regex("(\\w{2,3})(?:[-_]\\w{4})?(?:[-_]\\w{2})?")
        val match = languageCodeRegex.matchEntire(languageCode)
        if (match != null) {
            return match.groupValues[1].lowercase()
        }
        return "und"
    }

    fun trimToNull(originalStr: String?): String? {
        if (originalStr == null) return null
        val trimmed = originalStr.trim()
        return if (trimmed.isEmpty()) null else trimmed
    }

    fun <T : Any> checkNotNull(o: T?, message: String = "This object should not be null."): T {
        return o ?: throw NullPointerException(message)
    }

    fun joinAndSkipNulls(separator: String, vararg strings: String?): String? {
        var sb: StringBuilder? = null
        for (s in strings) {
            if (s != null) {
                val trimmed = s.trim()
                if (trimmed.isNotEmpty()) {
                    if (sb == null) {
                        sb = StringBuilder(trimmed)
                    } else {
                        sb.append(separator).append(trimmed)
                    }
                }
            }
        }
        return sb?.toString()
    }

    fun buildNameToKeyMap(
        keys: Array<String>?,
        names: Array<String>?,
        lnames: Array<String>?
    ): Map<String, String>? {
        if (keys == null) return null

        val nameToKeyMap = mutableMapOf<String, String>()
        val keyLength = keys.size

        for (k in keys) {
            nameToKeyMap[k.lowercase()] = k
        }
        if (names != null) {
            if (names.size > keyLength) {
                throw IllegalStateException("names length (${names.size}) is greater than keys length ($keyLength)")
            }
            for (i in 0 until keyLength) {
                if (i < names.size && names[i].isNotEmpty()) {
                    nameToKeyMap[names[i].lowercase()] = keys[i]
                }
            }
        }
        if (lnames != null) {
            if (lnames.size > keyLength) {
                throw IllegalStateException("lnames length (${lnames.size}) is greater than keys length ($keyLength)")
            }
            for (i in 0 until keyLength) {
                if (i < lnames.size && lnames[i].isNotEmpty()) {
                    nameToKeyMap[lnames[i].lowercase()] = keys[i]
                }
            }
        }
        return nameToKeyMap
    }

    fun getWidgetCompatibleLanguageCode(languageTag: String, currentCountry: String): String {
        val country = currentCountry.uppercase()
        if (nonLatinLocalLanguageCountries.containsKey(country)) {
            val localLang = nonLatinLocalLanguageCountries[country]
            // Standard parsing languageTag
            val parsedLang = getLanguageSubtag(languageTag)
            if (parsedLang != localLang) {
                // If it is not the local language, format as compatible lang tag with Latn script
                // (e.g. th_latn)
                val sb = StringBuilder(parsedLang)
                sb.append("_latn")
                // Check if languageTag contains regional subtag like US/TH
                val parts = languageTag.split(Regex("[-_]"))
                if (parts.size > 1 && parts.last().length == 2) {
                    sb.append("_").append(parts.last())
                }
                return sb.toString()
            }
        }
        return languageTag
    }

    fun toUpperCaseLocaleIndependent(value: String?): String? {
        return value?.uppercase()
    }

    fun toLowerCaseLocaleIndependent(value: String?): String? {
        return value?.lowercase()
    }
}
