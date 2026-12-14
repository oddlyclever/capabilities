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

enum class AddressDataKey {
    COUNTRIES,
    FMT,
    ID,
    ISOID,
    KEY,
    LANG,
    LANGUAGES,
    LFMT,
    LOCALITY_NAME_TYPE,
    REQUIRE,
    STATE_NAME_TYPE,
    SUBLOCALITY_NAME_TYPE,
    SUB_KEYS,
    SUB_LNAMES,
    SUB_MORES,
    SUB_NAMES,
    WIDTH_OVERRIDES,
    XZIP,
    ZIP,
    ZIP_NAME_TYPE,
    POSTPREFIX,
    POSTURL;

    companion object {
        private val ADDRESS_KEY_NAME_MAP: Map<String, AddressDataKey> =
            values().associateBy { it.name.lowercase() }

        fun get(keyname: String): AddressDataKey? {
            return ADDRESS_KEY_NAME_MAP[keyname.lowercase()]
        }
    }
}
