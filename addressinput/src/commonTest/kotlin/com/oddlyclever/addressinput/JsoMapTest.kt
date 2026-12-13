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

class JsoMapTest {
    private val VALID_JSON = "{\"a\":\"b\",\"c\":1,\"d\":{\"e\":\"f\"}}"
    private val INVALID_JSON = "!"

    @Test
    fun testBuildJsoMap() {
        assertNotNull(JsoMap.buildJsoMap(VALID_JSON))

        assertFails {
            JsoMap.buildJsoMap(INVALID_JSON)
        }
    }

    @Test
    fun testCreateEmptyJsoMap() {
        assertNotNull(JsoMap.createEmptyJsoMap())
    }

    @Test
    fun testDelKey() {
        val map = JsoMap.buildJsoMap(VALID_JSON)

        assertEquals("b", map["a"])
        map.delKey("a")
        assertNull(map["a"])

        map.delKey("b")
        map.delKey("c")
        map.delKey("d")
    }

    @Test
    fun testGet() {
        val map = JsoMap.buildJsoMap(VALID_JSON)
        assertEquals("b", map["a"])
        assertNull(map["b"])

        // c is 1 (an integer primitive), get will format it to String "1"
        assertEquals("1", map["c"])

        // d is a JSON object, so get should return null (mismatch)
        assertNull(map["d"])
    }

    @Test
    fun testGetInt() {
        val map = JsoMap.buildJsoMap(VALID_JSON)

        // a is a string, so getInt returns -1
        assertEquals(-1, map.getInt("a"))

        assertEquals(-1, map.getInt("b"))
        assertEquals(1, map.getInt("c"))

        // d is an object, so getInt returns -1
        assertEquals(-1, map.getInt("d"))
    }

    @Test
    fun testGetKeys() {
        val map = JsoMap.buildJsoMap(VALID_JSON)
        val keys = map.getKeys()
        assertNotNull(keys)
        assertEquals(3, keys.size)
        assertEquals(setOf("a", "c", "d"), keys.toSet())
    }

    @Test
    fun testGetObj() {
        val map = JsoMap.buildJsoMap(VALID_JSON)

        assertNull(map.getObj("a"))
        assertNull(map.getObj("b"))
        assertNull(map.getObj("c"))

        val obj = map.getObj("d")
        assertNotNull(obj)
        assertEquals("f", obj["e"])
    }

    @Test
    fun testContainsKey() {
        val map = JsoMap.buildJsoMap(VALID_JSON)
        assertTrue(map.containsKey("a"))
        assertFalse(map.containsKey("b"))
        assertTrue(map.containsKey("c"))
        assertTrue(map.containsKey("d"))
    }

    @Test
    fun testMergeData() {
        val mapA = JsoMap.createEmptyJsoMap()
        val mapB = JsoMap.createEmptyJsoMap()

        mapA.putInt("a", 1)
        mapA.putInt("b", 2)

        mapB.putInt("b", 3)
        mapB.putInt("c", 4)

        mapA.mergeData(mapB)
        assertEquals(1, mapA.getInt("a"))
        assertEquals(2, mapA.getInt("b"))
        assertEquals(4, mapA.getInt("c"))
    }

    @Test
    fun testPut() {
        val map = JsoMap.createEmptyJsoMap()

        map.put("a", "b")
        assertEquals("b", map["a"])

        map.put("a", "c")
        assertEquals("c", map["a"])
    }

    @Test
    fun testPutInt() {
        val map = JsoMap.createEmptyJsoMap()

        map.putInt("a", 1)
        assertEquals(1, map.getInt("a"))

        map.putInt("a", 2)
        assertEquals(2, map.getInt("a"))
    }

    @Test
    fun testPutObj() {
        val map = JsoMap.createEmptyJsoMap()
        val obj = JsoMap.createEmptyJsoMap()

        obj.putInt("a", 1)
        map.putObj("b", obj)
        assertEquals(obj.toString(), map.getObj("b").toString())

        obj.putInt("a", 2)
        map.putObj("b", obj)
        assertEquals(obj.toString(), map.getObj("b").toString())
    }

    @Test
    fun testString() {
        val map = JsoMap.buildJsoMap(VALID_JSON)
        map.delKey("c")
        map.delKey("d")
        assertEquals("JsoMap[\n(a:b)\n]", map.string())
    }
}
