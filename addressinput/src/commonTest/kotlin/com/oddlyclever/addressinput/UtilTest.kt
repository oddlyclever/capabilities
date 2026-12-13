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

class UtilTest {

    @Test
    fun testIsExplicitLatinScript() {
        // Should recognise Latin script in a variety of forms.
        assertTrue(Util.isExplicitLatinScript("zh-Latn"))
        assertTrue(Util.isExplicitLatinScript("ja_LATN"))
        assertTrue(Util.isExplicitLatinScript("und_LATN"))
        assertTrue(Util.isExplicitLatinScript("ja_LATN-JP"))
        assertTrue(Util.isExplicitLatinScript("ko-latn_JP"))
    }

    @Test
    fun testIsExplicitLatinScriptNonLatin() {
        assertFalse(Util.isExplicitLatinScript("ko"))
        assertFalse(Util.isExplicitLatinScript("KO"))
        assertFalse(Util.isExplicitLatinScript("ja"))
        assertFalse(Util.isExplicitLatinScript("ja-JP"))
        assertFalse(Util.isExplicitLatinScript("zh-Hans"))
        assertFalse(Util.isExplicitLatinScript("zh-Hans-CN"))
        assertFalse(Util.isExplicitLatinScript("zh-Hant"))
        assertFalse(Util.isExplicitLatinScript("zh-TW"))
        assertFalse(Util.isExplicitLatinScript("zh_TW"))
        assertFalse(Util.isExplicitLatinScript("ko"))
        assertFalse(Util.isExplicitLatinScript("ko_KR"))
        assertFalse(Util.isExplicitLatinScript("en"))
        assertFalse(Util.isExplicitLatinScript("EN"))
        assertFalse(Util.isExplicitLatinScript("ru"))
    }

    @Test
    fun testGetLanguageSubtag() {
        assertEquals("zh", Util.getLanguageSubtag("zh-Latn"))
        assertEquals("ja", Util.getLanguageSubtag("ja_LATN"))
        assertEquals("und", Util.getLanguageSubtag("und_LATN"))
        assertEquals("ja", Util.getLanguageSubtag("ja_LATN-JP"))
        assertEquals("ko", Util.getLanguageSubtag("ko"))
        assertEquals("ko", Util.getLanguageSubtag("KO"))
        assertEquals("ko", Util.getLanguageSubtag("ko-KR"))
        assertEquals("ko", Util.getLanguageSubtag("ko_kr"))
        assertEquals("und", Util.getLanguageSubtag("Not a language"))
    }

    @Test
    fun testTrimToNull() {
        assertEquals("Trimmed String", Util.trimToNull("  Trimmed String   "))
        assertEquals("Trimmed String", Util.trimToNull("  Trimmed String"))
        assertEquals("Trimmed String", Util.trimToNull("Trimmed String"))
        assertEquals(null, Util.trimToNull("  "))
        assertEquals(null, Util.trimToNull(null))
    }

    @Test
    fun testJoinAndSkipNulls() {
        val first = "String 1"
        val second = "String 2"
        val expectedString = "String 1-String 2"
        val nullString: String? = null
        assertEquals(expectedString, Util.joinAndSkipNulls("-", first, second))
        assertEquals(expectedString, Util.joinAndSkipNulls("-", first, second, nullString))
        assertEquals(expectedString, Util.joinAndSkipNulls("-", first, nullString, second))
        assertEquals(expectedString, Util.joinAndSkipNulls("-", first, nullString, " ", second))
        assertEquals(first, Util.joinAndSkipNulls("-", first, nullString))
        assertEquals(first, Util.joinAndSkipNulls("-", nullString, first))

        assertEquals(null, Util.joinAndSkipNulls("-", nullString))
        assertEquals(null, Util.joinAndSkipNulls("-", nullString, nullString))
        assertEquals(null, Util.joinAndSkipNulls("-", nullString, "", nullString))
    }

    @Test
    fun testGetWidgetCompatibleLanguageCodeCjkCountry() {
        // Latin language, CJK country. Need explicit Latin tag, and country should be retained.
        assertEquals("fr_latn_CA", Util.getWidgetCompatibleLanguageCode("fr_CA", "CN"))
        // Test that the locale returns the same language code, regardless of the case of the
        // initial input.
        assertEquals("fr_latn_CA", Util.getWidgetCompatibleLanguageCode("FR_CA", "CN"))
        // No country in the Locale language.
        assertEquals("fr_latn", Util.getWidgetCompatibleLanguageCode("fr", "CN"))
        // CJK language - but wrong country.
        assertEquals("ko_latn", Util.getWidgetCompatibleLanguageCode("ko", "CN"))
        assertEquals("zh_CN", Util.getWidgetCompatibleLanguageCode("zh_CN", "CN"))
    }

    @Test
    fun testGetWidgetCompatibleLanguageCodeThailand() {
        assertEquals("th_TH", Util.getWidgetCompatibleLanguageCode("th_TH", "TH"))
        // However, we assume Thai users prefer Latin names for China.
        assertEquals("th_latn_TH", Util.getWidgetCompatibleLanguageCode("th_TH", "CN"))
    }

    @Test
    fun testGetWidgetCompatibleLanguageCodeNonCjkCountry() {
        // Nothing should be changed for non-CJK countries, since their form layout is the same
        // regardless of language.
        assertEquals("fr_CA", Util.getWidgetCompatibleLanguageCode("fr_CA", "US"))
        // No country in the Locale language.
        assertEquals("fr", Util.getWidgetCompatibleLanguageCode("fr", "US"))
        // CJK language - should be unaltered too.
        assertEquals("ko", Util.getWidgetCompatibleLanguageCode("ko", "US"))
    }

    @Test
    fun testBuildNameToKeyMap() {
        val names = arrayOf("", "", "", "", "NEW PROVIDENCE")
        // We have one more key than name here.
        val keys = arrayOf("AB", "AC", "AD", "AE", "NP", "XX")
        val result = Util.buildNameToKeyMap(keys, names, null)
        // We should have the six keys, and the one name, in the end result. No empty-string names
        // should be present.
        assertNotNull(result)
        assertEquals(keys.size + 1, result.size)
        // The empty string should not be present.
        assertFalse(result.containsKey(""))

        // Try with Latin names instead.
        val resultWithLatin = Util.buildNameToKeyMap(keys, null, names)
        // We should have the six keys and the one Latin-script name in the end result.
        assertNotNull(resultWithLatin)
        assertEquals(keys.size + 1, resultWithLatin.size)
        val lnames = arrayOf("Other name")
        val resultMultiple = Util.buildNameToKeyMap(keys, names, lnames)
        // We should have the keys, plus the names in lnames and names.
        assertNotNull(resultMultiple)
        assertEquals(keys.size + 2, resultMultiple.size)
        assertTrue(resultMultiple.containsKey("other name"))
        assertTrue(resultMultiple.containsKey("new providence"))
        assertTrue(resultMultiple.containsKey("xx"))
        // The empty string should not be present.
        assertFalse(resultMultiple.containsKey(""))
    }
}
