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

import kotlinx.coroutines.*

class ClientData(private val cacheData: CacheData) : DataSource {

    private val bootstrapMap = mutableMapOf<String, JsoMap>()

    init {
        buildRegionalData()
    }

    suspend override fun get(key: String): AddressVerificationNodeData? {
        var jso = cacheData.getObj(key)
        if (jso == null) {
            fetchDataIfNotAvailable(key)
            jso = cacheData.getObj(key)
        }
        if (jso != null && isValidDataKey(key)) {
            return createNodeData(jso)
        }
        return null
    }

    override fun getDefaultData(key: String): AddressVerificationNodeData {
        var cleanKey = key
        if (cleanKey.split("/").size == 1) {
            val jso = bootstrapMap[cleanKey] ?: throw RuntimeException("key $cleanKey does not have bootstrap data")
            return createNodeData(jso)
        }

        cleanKey = getCountryKey(cleanKey)
        val jso = bootstrapMap[cleanKey] ?: throw RuntimeException("key $cleanKey does not have bootstrap data")
        return createNodeData(jso)
    }

    private fun getCountryKey(hierarchyKey: String): String {
        val parts = hierarchyKey.split("/")
        if (parts.size <= 1) {
            throw RuntimeException("Cannot get country key with key '$hierarchyKey'")
        }
        if (isCountryKey(hierarchyKey)) {
            return hierarchyKey
        }
        return parts[0] + "/" + parts[1]
    }

    private fun isCountryKey(hierarchyKey: String): Boolean {
        return hierarchyKey.split("/").size == 2
    }

    protected fun createNodeData(jso: JsoMap): AddressVerificationNodeData {
        val map = mutableMapOf<AddressDataKey, String>()
        for (k in jso.getKeys()) {
            val key = AddressDataKey.get(k) ?: continue
            val value = jso[key.name.lowercase()] ?: continue
            map[key] = value
        }
        return AddressVerificationNodeData(map)
    }

    private fun isValidDataKey(key: String): Boolean {
        return key.startsWith("data")
    }

    private fun buildRegionalData() {
        val countries = StringBuilder()
        for (countryCode in RegionDataConstants.getCountryFormatMap().keys) {
            countries.append(countryCode).append("~")
            val json = RegionDataConstants.getCountryFormatMap()[countryCode] ?: continue
            var jso: JsoMap? = null
            try {
                jso = JsoMap.buildJsoMap(json)
            } catch (e: Exception) {
                // Ignore
            }
            if (jso != null) {
                val data = AddressData.builder().setCountry(countryCode).build()
                val key = LookupKey.Builder(LookupKey.KeyType.DATA).setAddressData(data).build()
                bootstrapMap[key.toString()] = jso
            }
        }
        if (countries.isNotEmpty()) {
            countries.setLength(countries.length - 1)
        }

        val str = "{\"id\":\"data\",\"countries\": \"$countries\"}"
        var jsoData: JsoMap? = null
        try {
            jsoData = JsoMap.buildJsoMap(str)
        } catch (e: Exception) {
            // Ignore
        }
        if (jsoData != null) {
            bootstrapMap["data"] = jsoData
        }
    }

    private suspend fun fetchDataIfNotAvailable(key: String) {
        val jso = cacheData.getObj(key)
        if (jso == null) {
            val regionalData = bootstrapMap[key]
            if (LookupKey.hasValidKeyPrefix(key)) {
                val lookupKey = LookupKey.Builder(key).build()
                cacheData.fetchDynamicData(lookupKey, regionalData, null)
                if (cacheData.getObj(key) == null && isCountryKey(key)) {
                    cacheData.getFromRegionDataConstants(lookupKey)
                }
            }
        }
    }

    fun requestData(key: LookupKey, listener: DataLoadListener?) {
        val regionalData = bootstrapMap[key.toString()]
        // In KMP, we can run this inside a CoroutineScope
        // Since requestData is legacy void/callback API, we launch a coroutine to fetch
        // and invoke the listener.
        CoroutineScope(Dispatchers.Default).launch {
            cacheData.fetchDynamicData(key, regionalData, listener)
        }
    }
}
