package com.oddlyclever.addressinput

/**
 * Fetches the per-region address data that is not bundled with the library: the sub-region lists (provinces,
 * states, prefectures) and their postal-code rules, read from the address data service
 * ([SimpleClientCacheManager.PUBLIC_ADDRESS_SERVER] unless a [ClientCacheManager] names another).
 *
 * It is an interface rather than a built-in client so the library pulls in no HTTP stack: the consuming app adapts
 * the one it already has. It is called from background threads, for several regions at once. Without network data,
 * only the bundled country formats ([RegionDataConstants]) are known.
 */
interface AddressHttpClient {
    /**
     * The response body of a GET to [url], as text. A failure is thrown, and [CacheData] records the key as
     * unavailable rather than retrying it.
     */
    suspend fun getJsonString(url: String, timeoutMillis: Long): String
}
