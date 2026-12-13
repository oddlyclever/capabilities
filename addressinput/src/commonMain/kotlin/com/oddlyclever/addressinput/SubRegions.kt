package com.oddlyclever.addressinput

/**
 * A first-level subdivision of a country as the address data records it: the [key] an [AddressData] holds as its
 * administrative area (`ON`), and the [name] a person reads (`Ontario`).
 *
 * Both are exposed because they are used for different things. An address is verified and formatted by key, but
 * a consumer that stores what a person reads, or receives a name from a geocoder, has to translate between the two,
 * and only the region data knows the pairing.
 */
data class SubRegion(val key: String, val name: String)

/**
 * The first-level subdivisions of [countryCode] (CLDR region code, `CA`), in the data's own order, or empty when the
 * country has none or its data could not be loaded. Loading may fetch through the [AddressHttpClient] behind this
 * [ClientData].
 */
suspend fun ClientData.subRegions(countryCode: String): List<SubRegion> {
    val node = get("data/$countryCode") ?: return emptyList()
    val keys = node[AddressDataKey.SUB_KEYS]?.split("~")?.filter { it.isNotEmpty() } ?: return emptyList()
    val names = node[AddressDataKey.SUB_NAMES]?.split("~")?.filter { it.isNotEmpty() }
    return keys.mapIndexed { index, key -> SubRegion(key = key, name = names?.getOrNull(index) ?: key) }
}

/**
 * The key of the sub-region [value] names, matching its key or its name without regard to case, or null when
 * none matches. This is how a stored name (`Ontario`) or a geocoder's (`ontario`) becomes the key an [AddressData]
 * needs (`ON`).
 */
fun List<SubRegion>.keyFor(value: String?): String? {
    val wanted = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    return firstOrNull { it.key.equals(wanted, ignoreCase = true) || it.name.equals(wanted, ignoreCase = true) }?.key
}

/** The name of the sub-region with [key], or the key itself when none has it, so a value is never lost. */
fun List<SubRegion>.nameFor(key: String?): String? {
    val wanted = key?.takeIf { it.isNotEmpty() } ?: return null
    return firstOrNull { it.key == wanted }?.name ?: wanted
}
