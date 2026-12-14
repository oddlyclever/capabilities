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

/**
 * Where [CacheData] keeps fetched region data between runs, and which server it asks. [SimpleClientCacheManager], the
 * default, keeps none and asks Google's public service.
 *
 * [get] and [put] are called from background threads, for different keys at the same time, so an implementation has to
 * allow that.
 */
interface ClientCacheManager {
    /** The data kept for [key], as [put] was given it, or an empty string when there is none. */
    fun get(key: String): String

    /** Keeps [data], a JSON object, for [key]. */
    fun put(key: String, data: String)

    /** The address data service to ask, without a trailing slash. */
    fun getAddressServerUrl(): String
}
