# addressinput

The full documentation of [`addressinput`](https://github.com/oddlyclever/capabilities/blob/HEAD/addressinput/README.md): each country's address fields, order and labels, its postal-code rules, and the verification and formatting of an address against them. Its README covers installing it and a first use, and its KDoc is the API reference; this section covers the rest. The form is [addressinput-compose](Addressinput-Compose).

## The network is yours

The country formats are bundled (`RegionDataConstants`). The sub-region lists (provinces, states, prefectures) and their postal-code rules are not: they are fetched from the address data service on first use and cached. The library has no HTTP stack of its own, so you adapt the one you have to `AddressHttpClient`:

```kotlin
class KtorAddressHttpClient(private val client: HttpClient) : AddressHttpClient {
    override suspend fun getJsonString(url: String, timeoutMillis: Long): String =
        client.get(url) { timeout { requestTimeoutMillis = timeoutMillis } }.bodyAsText()
}

val clientData = ClientData(CacheData(KtorAddressHttpClient(myClient)))
```

A key that fails to load is remembered as unavailable and not fetched again by that `CacheData`; verification and formatting carry on with the bundled data, which has each country's fields but no sub-regions and no postal-code rules. Make a new `CacheData` to try again, such as when the network is back.

The service is Google's public one, `https://chromium-i18n.appspot.com/ssl-address`, unless your `ClientCacheManager` names another, and it is told which country, province and listed place an address is in. That interface is also where fetched data is kept between runs: the default keeps none.

Keep one `CacheData` for the whole app. What it fetches stays in it, and one made for each screen fetches the same data again. It may be used from many threads at once, as a server does: a region that several requests want at the same time is fetched once. Your `AddressHttpClient` and `ClientCacheManager` are called from several threads at once too, so they have to allow it.

## Verify

```kotlin
val verifier = StandardAddressVerifier(FieldVerifier(clientData))

val address = AddressData.builder()
    .setCountry("CA")
    .setAdminArea("ON")
    .setLocality("Sault Ste. Marie")
    .setAddressLines(listOf("1 Example Street"))
    .setPostalCode("P6A 6J8")
    .build()

val problems = AddressProblems()
verifier.verify(address, problems)
problems.getProblem(AddressField.POSTAL_CODE) // null when the postal code fits the country's rule
```

Give each call an empty `AddressProblems`. Verification goes from the country down and stops refining at the first problem, so one left over from an earlier address makes the next be checked against no country at all.

The administrative area is a key: set `ON`, not `Ontario`. A name passes without a problem, but the province's own postal-code rule is then not applied. The country is an upper-case two-letter code; in lower case it is not refused, but the province and the postal code come back as `UNEXPECTED_FIELD`.

A street is one field to the verifier, `STREET_ADDRESS`, and two to a form, `ADDRESS_LINE_1` and `ADDRESS_LINE_2`.

## Format

```kotlin
val lines = FormatInterpreter(FormOptions().createSnapshot()).getEnvelopeAddress(address)
// ["1 Example Street", "Sault Ste. Marie ON P6A 6J8"]
```

## Sub-regions: key and name

An `AddressData` holds the administrative area by its key (`ON`); people read, and geocoders return, its name (`Ontario`). `subRegions` reads a country's pairs from the region data, and `keyFor` and `nameFor` translate:

```kotlin
val provinces = clientData.subRegions("CA")   // suspending: [SubRegion("AB", "Alberta"), …, SubRegion("ON", "Ontario"), …]
provinces.keyFor("ontario")                  // "ON"
provinces.nameFor("ON")                      // "Ontario"
```

## Why it is built this way

- **The network is the app's.** The library brings no HTTP stack, so it adds none to an app that has one, and the app decides about proxies, timeouts and consent.
- **Failures are quiet.** The bundled formats are enough to lay out an address and to say which fields are required, so a failed fetch takes rules away rather than throwing. The cost is that an address can pass offline and have a problem online.
- **No UI in the base.** A server that prints shipping labels needs the rules and not Compose, so the form is a part of its own.

A new page about this module alone goes here, numbered like every other document in the knowledge base. Knowledge that spans several modules goes in the shared sections instead.
