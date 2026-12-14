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

class RegionData private constructor(
    val key: String,
    val name: String?
) {

    fun getDisplayName(): String {
        return name ?: key
    }

    fun isValidName(subkey: String?): Boolean {
        if (subkey == null) return false
        return subkey.equals(key, ignoreCase = true) || subkey.equals(name, ignoreCase = true)
    }

    class Builder {
        private var key: String = ""
        private var name: String? = null

        fun setKey(key: String): Builder {
            Util.checkNotNull(key, "Key should not be null.")
            this.key = key
            return this
        }

        fun setName(name: String?): Builder {
            this.name = Util.trimToNull(name)
            return this
        }

        fun build(): RegionData {
            return RegionData(key, name)
        }
    }
}
