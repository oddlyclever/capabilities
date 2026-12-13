# addressinput-compose

A Material 3 address form for Compose Multiplatform over [`addressinput`](../README.md): a country picker, then the fields that country's addresses use, in its order and with its labels, each verified as it changes. The administrative area is a menu of the country's sub-regions when it has them.

**Targets:** JVM · Android · iOS (arm64, simulator) · JS · wasmJs · macOS (arm64). Linux and Windows native are left out because Compose UI does not build for them.

## Install

```kotlin
implementation("com.oddlyclever.addressinput:addressinput-compose:0.0.10")
```

The package is `com.oddlyclever.addressinput.compose`. It brings `addressinput` with it. There is nothing to initialise, and Koin is not needed.

## Use

```kotlin
var address by remember { mutableStateOf(AddressData.builder().setCountry("CA").build()) }
val verifier = remember(clientData) { StandardAddressVerifier(FieldVerifier(clientData)) }

AddressInputForm(
    address = address,
    onAddressChanged = { address = it },
    clientData = clientData,
    verifier = verifier,
)
```

`clientData` is `addressinput`'s, over the app's own HTTP client; [its README](../README.md) shows how to make one. Colours, shapes and type come from the caller's `MaterialTheme`, and labels, messages, hidden fields and shown problems are parameters.

## Documentation

The full documentation is in the module's section of the [knowledge base](../../docs/knowledge/addressinput-compose/README.md), which is mirrored to the repository's wiki: what the form keeps and sends, what an app decides, and saving an address.

## For coding agents

The module ships an [Agent Skill](https://agentskills.io/specification), `com-oddlyclever-addressinput-addressinput-compose`, for the agents of projects that depend on it: what the library is for, how it's meant to be called, and the mistakes that compile. It is written at [src/commonMain/skills/com-oddlyclever-addressinput-addressinput-compose/SKILL.md](src/commonMain/skills/com-oddlyclever-addressinput-addressinput-compose/SKILL.md) and published inside every sources jar, at `commonMain/skills/com-oddlyclever-addressinput-addressinput-compose/`.

## License

Apache License 2.0. The rules the form shows come from `addressinput`, a port of Google's libaddressinput; the family's [LICENSE](../LICENSE) and [NOTICE](../NOTICE) are included under `META-INF` in every published jar.
