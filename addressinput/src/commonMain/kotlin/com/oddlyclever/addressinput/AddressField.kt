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

enum class AddressField(private val idChar: Char) {
    COUNTRY('R'),
    @Deprecated("Use STREET_ADDRESS instead.")
    ADDRESS_LINE_1('1'),
    @Deprecated("Use STREET_ADDRESS instead.")
    ADDRESS_LINE_2('2'),
    STREET_ADDRESS('A'),
    ADMIN_AREA('S'),
    LOCALITY('C'),
    DEPENDENT_LOCALITY('D'),
    POSTAL_CODE('Z'),
    SORTING_CODE('X'),
    RECIPIENT('N'),
    ORGANIZATION('O'),
    LANDMARK_ADDRESS_DESCRIPTOR('T'),
    LANDMARK_AFFIX('F'),
    LANDMARK_NAME('L');

    enum class WidthType {
        LONG,
        SHORT;

        companion object {
            fun of(c: Char): WidthType {
                return when (c) {
                    'N', 'S' -> SHORT
                    'L' -> LONG
                    else -> throw IllegalArgumentException("invalid width character: $c")
                }
            }
        }
    }

    fun getChar(): Char = idChar

    fun getDefaultWidthType(): WidthType {
        return if (this == POSTAL_CODE || this == SORTING_CODE) WidthType.SHORT else WidthType.LONG
    }

    companion object {
        private val FIELD_MAPPING: Map<Char, AddressField> = values().associateBy { it.getChar() }

        fun of(c: Char): AddressField {
            return FIELD_MAPPING[c] ?: throw IllegalArgumentException("invalid field character: $c")
        }
    }
}
