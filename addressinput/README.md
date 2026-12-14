# addressinput

A Kotlin Multiplatform port of Google's [libaddressinput](https://github.com/google/libaddressinput): for each country, which address fields it uses, in what order and under what names, its postal-code rules, and verification and formatting of an address against them.

**No UI, by design.** A server can format and verify an address with no UI framework on its classpath. The form is a part of its own, [`addressinput-compose`](compose/README.md), which depends on this one.

**Targets:** JVM · Android · iOS (arm64, simulator) · JS · wasmJs · macOS (arm64) · Linux (x64, arm64) · Windows (x64)

## Install

```kotlin
implementation("com.oddlyclever.addressinput:addressinput:0.0.10")
```

The package is `com.oddlyclever.addressinput`. There is no platform setup: everything is constructed directly, and Koin is not needed.

## Use

The country formats are bundled. The lists of provinces, states and prefectures, and their postal-code rules, are fetched from Google's public address data service when first needed. The library has no HTTP stack of its own, so adapt the one you have to `AddressHttpClient`, and keep one `ClientData` for the app:

```kotlin
class KtorAddressHttpClient(private val client: HttpClient) : AddressHttpClient {
    override suspend fun getJsonString(url: String, timeoutMillis: Long): String =
        client.get(url) { timeout { requestTimeoutMillis = timeoutMillis } }.bodyAsText()
}

val clientData = ClientData(CacheData(KtorAddressHttpClient(myClient)))
```

Verify an address, with a new `AddressProblems` each time:

```kotlin
val verifier = StandardAddressVerifier(FieldVerifier(clientData))

val address = AddressData.builder()
    .setCountry("CA")
    .setAdminArea("ON")
    .setLocality("Toronto")
    .setAddressLines(listOf("1 Example Street"))
    .setPostalCode("M5V 2T6")
    .build()

val problems = AddressProblems()
verifier.verify(address, problems)
problems.getProblem(AddressField.POSTAL_CODE) // null when the postal code fits the country's rule
```

Lay it out as its country does:

```kotlin
val lines = FormatInterpreter(FormOptions().createSnapshot()).getEnvelopeAddress(address)
// ["1 Example Street", "Toronto ON M5V 2T6"]
```

## Documentation

The full documentation is in the module's section of the [knowledge base](../docs/knowledge/addressinput/README.md), which is mirrored to the repository's wiki: what is bundled and what is fetched, what the data service is told, caching, verification, and sub-region keys and names.

## For coding agents

The module ships an [Agent Skill](https://agentskills.io/specification), `com-oddlyclever-addressinput-addressinput`, for the agents of projects that depend on it: what the library is for, how it's meant to be called, and the mistakes that compile. It is written at [src/commonMain/skills/com-oddlyclever-addressinput-addressinput/SKILL.md](src/commonMain/skills/com-oddlyclever-addressinput-addressinput/SKILL.md) and published inside every sources jar, at `commonMain/skills/com-oddlyclever-addressinput-addressinput/`.

## Third-party code

This module is derived from libaddressinput (https://github.com/google/libaddressinput), Copyright (C) 2010 Google Inc., licensed under the Apache License, Version 2.0. It is a Kotlin Multiplatform port of the original Java implementation: the verification rules, data-key and lookup-key construction, format interpretation and region data are derived from it. Source files derived from it keep Google's copyright notice and carry a notice describing the modification; `AddressHttpClient` and `SubRegions` are original to this module.

Google Inc. does not endorse this port, and no endorsement is implied. The names "Google" and "libaddressinput" are used only to identify the origin of the derived work.

See [LICENSE](LICENSE) and [NOTICE](NOTICE), which are also included under `META-INF` in every jar the family publishes.
