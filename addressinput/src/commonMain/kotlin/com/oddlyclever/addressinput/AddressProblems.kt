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

class AddressProblems {
    private val problems = mutableMapOf<AddressField, AddressProblemType>()

    fun add(addressField: AddressField, problem: AddressProblemType) {
        problems[addressField] = problem
    }

    fun isEmpty(): Boolean {
        return problems.isEmpty()
    }

    override fun toString(): String {
        return problems.toString()
    }

    fun clear() {
        problems.clear()
    }

    fun getProblem(addressField: AddressField): AddressProblemType? {
        return problems[addressField]
    }

    fun getProblems(): Map<AddressField, AddressProblemType> {
        return problems
    }

    fun copyInto(other: AddressProblems) {
        for ((key, value) in problems) {
            other.add(key, value)
        }
    }
}
