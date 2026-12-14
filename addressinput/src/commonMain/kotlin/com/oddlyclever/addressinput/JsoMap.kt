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

import kotlinx.serialization.json.*

class JsoMap private constructor(
    internal val map: MutableMap<String, JsonElement>
) {

    fun delKey(key: String) {
        map.remove(key)
    }

    operator fun get(key: String): String? {
        val element = map[key] ?: return null
        if (element is JsonPrimitive) {
            if (element.isString) {
                return element.content
            }
            // Some keys are integers (like 1, 2) but requested as String.
            return element.content
        }
        return null
    }

    fun getObject(name: String): Any? {
        val element = map[name] ?: return null
        return when (element) {
            is JsonPrimitive -> {
                if (element.isString) element.content
                else element.intOrNull ?: element.booleanOrNull ?: element.content
            }
            is JsonObject -> JsoMap(element.toMutableMap())
            is JsonArray -> element // Or map to list of JsoMap if object list
        }
    }

    fun getInt(key: String): Int {
        val element = map[key] ?: return -1
        if (element is JsonPrimitive) {
            return element.intOrNull ?: -1
        }
        return -1
    }

    // In KMP, we return a List of keys instead of a JSONArray.
    // However, if we need it as a JSON format representation of keys, we can provide getKeysList()
    // or return a List<String>.
    fun getKeys(): List<String> {
        return map.keys.toList()
    }

    fun getObj(key: String): JsoMap? {
        val element = map[key] ?: return null
        if (element is JsonObject) {
            return JsoMap(element.toMutableMap())
        }
        return null
    }

    fun containsKey(key: String): Boolean {
        return map.containsKey(key)
    }

    fun mergeData(obj: JsoMap?) {
        if (obj == null) return
        for ((key, value) in obj.map) {
            if (!map.containsKey(key)) {
                map[key] = value
            }
        }
    }

    fun put(key: String, value: String) {
        map[key] = JsonPrimitive(value)
    }

    fun putInt(key: String, value: Int) {
        map[key] = JsonPrimitive(value)
    }

    fun putObj(key: String, value: JsoMap) {
        map[key] = JsonObject(value.map.toMap())
    }

    /** A copy of this with [value] at [key], for a map that other threads may be reading, which [putObj] would change. */
    internal fun withObj(key: String, value: JsoMap): JsoMap =
        JsoMap(map.toMutableMap().also { it[key] = JsonObject(value.map.toMap()) })

    fun length(): Int {
        return map.size
    }

    override fun toString(): String {
        return JsonObject(map.toMap()).toString()
    }

    fun string(): String {
        val sb = StringBuilder("JsoMap[\n")
        for (key in getKeys()) {
            sb.append('(').append(key).append(':').append(get(key)).append(")\n")
        }
        sb.append(']')
        return sb.toString()
    }

    companion object {
        private val jsonParser = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        fun buildJsoMap(json: String): JsoMap {
            val element = jsonParser.parseToJsonElement(json)
            if (element is JsonObject) {
                return JsoMap(element.toMutableMap())
            }
            throw IllegalArgumentException("Provided string is not a JSON object")
        }

        fun createEmptyJsoMap(): JsoMap {
            return JsoMap(mutableMapOf())
        }
    }
}
