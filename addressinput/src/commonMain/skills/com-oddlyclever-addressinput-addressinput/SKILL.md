---
name: com-oddlyclever-addressinput-addressinput
description: >-
  Validate a postal address and print it the way its country does, in Kotlin
  Multiplatform: which fields an address form needs in each country and in what
  order, which are required, whether a postal code, ZIP code or postcode fits the
  country and the state or province, the states, provinces or prefectures of a
  country with their codes, and the lines for an envelope or shipping label. A
  port of Google's libaddressinput, for use instead of it in common code, and
  instead of a hand-written postal-code regex, a country-to-fields table or a
  list of states. Works on a server as well as in an app, with no UI. Not for
  finding or autocompleting an address, geocoding it, or telling whether it
  exists; the ready-made Compose form is
  com.oddlyclever.addressinput:addressinput-compose.
license: Apache-2.0
metadata:
  version: "0.0.10"
  repository: https://github.com/oddlyclever/capabilities
---

# addressinput

`com.oddlyclever.addressinput:addressinput`, package `com.oddlyclever.addressinput`. Called from Kotlin only: there is no Swift or JavaScript surface. JVM, Android, iOS, JS, wasmJs, macOS arm64, Linux x64 and arm64, Windows x64.

## What it solves

An address is not the same set of fields everywhere. Japan has prefectures, Singapore has no state, Germany puts the postal code before the city, and what counts as a valid code differs by country and then by province. This library knows each country's fields, their order, which are required and how the address is laid out, and checks one against those rules.

## How it is meant to be used

The formats are bundled. The lists of states and provinces and the postal-code rules are fetched when first needed, through an HTTP client the app already has:

```kotlin
class KtorAddressHttpClient(private val client: HttpClient) : AddressHttpClient {
    override suspend fun getJsonString(url: String, timeoutMillis: Long): String =
        client.get(url) { timeout { requestTimeoutMillis = timeoutMillis } }.bodyAsText()
}

val clientData = ClientData(CacheData(KtorAddressHttpClient(httpClient)))   // keep one for the whole app
```

Build an address, then verify it, with a new `AddressProblems` each time:

```kotlin
val address = AddressData.builder()
    .setCountry("CA").setAdminArea("ON").setLocality("Toronto")
    .setAddressLines(listOf("1 Example Street")).setPostalCode("M5V 2T6")
    .build()

val problems = AddressProblems()
StandardAddressVerifier(FieldVerifier(clientData)).verify(address, problems)   // suspending
problems.getProblem(AddressField.POSTAL_CODE)                                  // null, or what is wrong
```

Lay it out, and list a country's fields or its states:

```kotlin
val format = FormatInterpreter(FormOptions().createSnapshot())
format.getEnvelopeAddress(address)                             // ["1 Example Street", "Toronto ON M5V 2T6"]
format.getAddressFieldOrder(scriptType, "CA")                  // a LookupKey.ScriptType: LOCAL, or LATIN for a romanised address
FormatInterpreter.getRequiredFields("CA")

val provinces = clientData.subRegions("CA")                    // suspending
provinces.keyFor("ontario")                                    // "ON"
provinces.nameFor("ON")                                        // "Ontario"
```

## Invariants and traps

**`verify` adds to the `AddressProblems` it is given, and reads it too.** It works from the country down and stops refining at the first problem. Pass one that still holds an earlier address's problem and the next address is checked against no country: a good postal code comes back as `UNEXPECTED_FIELD`.

**The administrative area is a key, not a name.** Set `"ON"`, not `"Ontario"`. A name passes without a problem, but the province's own postal-code rule is then not applied, and an envelope prints the name. `keyFor` turns a name into its key.

**The country is an upper-case two-letter code.** `"ca"` is not refused, but the province and the postal code then come back as `UNEXPECTED_FIELD`.

**A failed request is not tried again by that `CacheData`.** An app that started offline has an empty `subRegions` and no postal-code rules until it makes a new one. Meanwhile the bundled data still says which fields a country uses and requires. No exception is thrown.

**One `ClientData` serves every thread; one `AddressProblems` serves one address.** `CacheData`, `ClientData`, `FieldVerifier` and `StandardAddressVerifier` may be shared by a whole server, and a region wanted by many requests at once is fetched once. The `AddressHttpClient` and any `ClientCacheManager` given to them are called from several threads at once, so they have to allow it.

**The data comes from Google's public service**, `https://chromium-i18n.appspot.com/ssl-address`, and it is asked for the country, the province and any listed place an address is in. A `ClientCacheManager` passed to `CacheData` names another server in `getAddressServerUrl()`, and is where fetched data is kept between runs. The default keeps none.

**A street is one field to the verifier and two to a form.** Its problem is under `STREET_ADDRESS`, while `getAddressFieldOrder` lists `ADDRESS_LINE_1` and `ADDRESS_LINE_2`.

**`UNKNOWN_VALUE` for a province can only come from fetched data**, so the same address can have no problem offline and one online.

## What moved, and what it used to be called

This is the first release. Coming from Google's Java library: there is no `AddressWidget` here, nothing needs an Android `Context`, and `com.google.i18n.addressinput.common` is `com.oddlyclever.addressinput`. `verify` is a suspending function and takes no listener. `AddressData` has properties, such as `postalCountry`, in place of getters.

## What it is not for

Whether an address exists, where it is, or completing one as it is typed. Splitting a single line of text into fields. Phone numbers. A form to show: `com.oddlyclever.addressinput:addressinput-compose` has one.
