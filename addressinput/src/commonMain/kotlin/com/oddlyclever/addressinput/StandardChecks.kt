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

object StandardChecks {
    val PROBLEM_MAP: Map<AddressField, List<AddressProblemType>> = mapOf(
        AddressField.COUNTRY to listOf(
            AddressProblemType.UNEXPECTED_FIELD,
            AddressProblemType.MISSING_REQUIRED_FIELD,
            AddressProblemType.UNKNOWN_VALUE
        ),
        AddressField.ADMIN_AREA to listOf(
            AddressProblemType.UNEXPECTED_FIELD,
            AddressProblemType.MISSING_REQUIRED_FIELD,
            AddressProblemType.UNKNOWN_VALUE
        ),
        AddressField.LOCALITY to listOf(
            AddressProblemType.UNEXPECTED_FIELD,
            AddressProblemType.MISSING_REQUIRED_FIELD,
            AddressProblemType.UNKNOWN_VALUE
        ),
        AddressField.DEPENDENT_LOCALITY to listOf(
            AddressProblemType.UNEXPECTED_FIELD,
            AddressProblemType.MISSING_REQUIRED_FIELD,
            AddressProblemType.UNKNOWN_VALUE
        ),
        AddressField.POSTAL_CODE to listOf(
            AddressProblemType.UNEXPECTED_FIELD,
            AddressProblemType.MISSING_REQUIRED_FIELD,
            AddressProblemType.INVALID_FORMAT,
            AddressProblemType.MISMATCHING_VALUE
        ),
        AddressField.STREET_ADDRESS to listOf(
            AddressProblemType.UNEXPECTED_FIELD,
            AddressProblemType.MISSING_REQUIRED_FIELD
        ),
        AddressField.SORTING_CODE to listOf(
            AddressProblemType.UNEXPECTED_FIELD,
            AddressProblemType.MISSING_REQUIRED_FIELD
        ),
        AddressField.ORGANIZATION to listOf(
            AddressProblemType.UNEXPECTED_FIELD,
            AddressProblemType.MISSING_REQUIRED_FIELD
        ),
        AddressField.RECIPIENT to listOf(
            AddressProblemType.UNEXPECTED_FIELD,
            AddressProblemType.MISSING_REQUIRED_FIELD
        )
    )
}
