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

import com.oddlyclever.addressinput.Util.toUpperCaseLocaleIndependent

class FormOptions {
    private val hiddenFields = mutableSetOf<AddressField>()
    private val readonlyFields = mutableSetOf<AddressField>()
    private val blacklistedRegions = mutableSetOf<String>()
    private val customFieldOrder = mutableMapOf<String, List<AddressField>>()

    fun setHidden(field: AddressField): FormOptions {
        hiddenFields.add(field)
        return this
    }

    fun setReadonly(field: AddressField): FormOptions {
        readonlyFields.add(field)
        return this
    }

    fun setCustomFieldOrder(regionCode: String, vararg fields: AddressField): FormOptions {
        val fieldList = fields.toList()
        if (fieldList.isNotEmpty()) {
            if (fieldList.toSet().size != fieldList.size) {
                throw IllegalArgumentException("duplicate address field: $fieldList")
            }
            customFieldOrder[regionCode] = fieldList
        } else {
            customFieldOrder.remove(regionCode)
        }
        return this
    }

    fun blacklistRegion(regionCode: String): FormOptions {
        val cleanCode = Util.toUpperCaseLocaleIndependent(regionCode)
            ?: throw NullPointerException("regionCode cannot be null")
        blacklistedRegions.add(cleanCode)
        return this
    }

    fun createSnapshot(): Snapshot {
        return Snapshot(this)
    }

    class Snapshot(options: FormOptions) {
        private val hiddenFields: Set<AddressField> = options.hiddenFields.toSet()
        private val readonlyFields: Set<AddressField> = options.readonlyFields.toSet()
        private val blacklistedRegions: Set<String> = options.blacklistedRegions.toSet()
        private val customFieldOrder: Map<String, List<AddressField>> = options.customFieldOrder.toMap()

        fun isHidden(field: AddressField): Boolean {
            return hiddenFields.contains(field)
        }

        fun isReadonly(field: AddressField): Boolean {
            return readonlyFields.contains(field)
        }

        fun getCustomFieldOrder(regionCode: String): List<AddressField>? {
            return customFieldOrder[regionCode]
        }

        fun isBlacklistedRegion(regionCode: String): Boolean {
            return blacklistedRegions.contains(toUpperCaseLocaleIndependent(regionCode))
        }
    }
}
