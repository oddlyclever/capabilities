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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The region data an app has fetched, and the fetching of what it has not. Make one and keep it for the whole app: what
 * it fetches stays in it, and one made for each screen or each request fetches the same data again.
 *
 * It may be used from any number of threads at once, as a server does. A region that several callers want at the same
 * time is asked for once, and a key that failed is not asked for again. The app's [AddressHttpClient] and
 * [ClientCacheManager] are called from background threads, for different regions at the same time, so they have to allow
 * that too.
 */
class CacheData {
    private val clientCacheManager: ClientCacheManager
    private val httpClient: AddressHttpClient
    private val serviceUrl: String

    // Read without a lock, by calls that do not suspend, while fetches on other threads add to them. So neither is ever
    // changed in place: a write swaps in a new copy, and a reader sees the one before it or the one after.
    private val cache: MutableStateFlow<JsoMap>
    private val badKeys = MutableStateFlow(emptySet<String>())

    // Guards activeRequests.
    private val mutex = Mutex()
    private val activeRequests = mutableMapOf<String, Deferred<JsoMap?>>()

    constructor(httpClient: AddressHttpClient) : this(SimpleClientCacheManager(), httpClient)

    constructor(clientCacheManager: ClientCacheManager, httpClient: AddressHttpClient) {
        this.clientCacheManager = clientCacheManager
        this.httpClient = httpClient
        this.serviceUrl = this.clientCacheManager.getAddressServerUrl()
        this.cache = MutableStateFlow(JsoMap.createEmptyJsoMap())
    }

    constructor(jsonString: String, httpClient: AddressHttpClient) {
        this.clientCacheManager = SimpleClientCacheManager()
        this.httpClient = httpClient
        this.serviceUrl = clientCacheManager.getAddressServerUrl()
        val tempMap = try {
            JsoMap.buildJsoMap(jsonString)
        } catch (e: Exception) {
            JsoMap.createEmptyJsoMap()
        }
        this.cache = MutableStateFlow(tempMap)
    }

    fun containsKey(key: String): Boolean = cache.value.containsKey(key)

    fun get(key: String): String? = cache.value.get(key)

    fun getObj(key: String): JsoMap? = cache.value.getObj(key)

    fun getJsonString(): String = cache.value.toString()

    fun getFromRegionDataConstants(key: LookupKey) {
        val region = key.getValueForUpperLevelField(AddressField.COUNTRY)
        val data = RegionDataConstants.getCountryFormatMap()[region]
        if (data != null) {
            try {
                // The bundled data has no id, which is how a verifier knows what country it is verifying for.
                val keyStr = key.toString()
                addToJsoMap(keyStr, JsoMap.buildJsoMap(data).also { if (!it.containsKey(ID)) it.put(ID, keyStr) })
            } catch (e: Exception) {
                // Ignore
            }
        }
    }

    suspend fun fetchDynamicData(key: LookupKey, existingJso: JsoMap?, listener: DataLoadListener?): JsoMap? {
        val keyStr = key.toString()
        listener?.dataLoadingBegin()

        if (isSettled(keyStr)) {
            val result = getObj(keyStr)
            listener?.dataLoadingEnd()
            return result
        }

        val deferred = mutex.withLock {
            // Settled since the check above: the request that did it has left activeRequests, so asking now would be a
            // second one.
            if (isSettled(keyStr)) null else activeRequests.getOrPut(keyStr) {
                CoroutineScope(Dispatchers.Default).async {
                    try {
                        val clientCached = clientCacheManager.get(keyStr)
                        if (clientCached.isNotEmpty()) {
                            try {
                                val parsed = parseRegion(clientCached)
                                mergeAndCache(keyStr, parsed, existingJso)
                                return@async parsed
                            } catch (e: Exception) {
                                // Ignore
                            }
                        }

                        val url = "$serviceUrl/$keyStr"
                        val response = httpClient.getJsonString(url, TIMEOUT_MILLIS)
                        val parsed = parseRegion(response)
                        mergeAndCache(keyStr, parsed, existingJso)

                        clientCacheManager.put(keyStr, parsed.toString())
                        parsed
                    } catch (e: Exception) {
                        badKeys.update { it + keyStr }
                        null
                    } finally {
                        mutex.withLock {
                            activeRequests.remove(keyStr)
                        }
                    }
                }
            }
        }

        val result = if (deferred != null) deferred.await() else getObj(keyStr)
        listener?.dataLoadingEnd()
        return result
    }

    /** Whether [key] needs no request: its region is here, or asking for it has failed. */
    private fun isSettled(key: String): Boolean = containsKey(key) || key in badKeys.value

    /** The region in [json]. The service answers `{}` for a key it does not have, which is refused: every region has an id. */
    private fun parseRegion(json: String): JsoMap =
        JsoMap.buildJsoMap(json).also { require(it.containsKey(ID)) { "no region in the data" } }

    private fun mergeAndCache(keyStr: String, map: JsoMap, existingJso: JsoMap?) {
        if (existingJso != null) {
            map.mergeData(existingJso)
        }
        addToJsoMap(keyStr, map)
    }

    fun addToJsoMap(id: String, map: JsoMap) {
        cache.update { it.withObj(id, map) }
    }

    fun isEmpty(): Boolean {
        return cache.value.length() == 0
    }

    companion object {
        private const val TIMEOUT_MILLIS = 5000L
        private const val ID = "id"
    }
}
