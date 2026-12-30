# addressinput-compose

The full documentation of [`addressinput-compose`](https://github.com/oddlyclever/capabilities/blob/HEAD/addressinput/compose/README.md): a Material 3 address form for Compose Multiplatform over [addressinput](Addressinput). Its README covers installing it and a first use, and its KDoc is the API reference; this section covers the rest.

## What the form keeps, and what it sends

The form holds no state beyond its open menus: `address` is the whole value, and every edit comes back through `onAddressChanged`. Choosing another country starts an empty address in that country, since the other fields' meaning depends on it.

The verifier runs at every change, and asks the address data service for a country when it is chosen, for a province when one is, and below that only for a place the data lists. Nothing else a person types is sent.

Make `clientData`, `verifier` and `formOptions` once, outside the composable or in `remember`. A `CacheData` made again at each recomposition has nothing in it, so the same data is fetched at every edit.

## What you decide

Everything that is policy rather than mechanism is a parameter:

- `formOptions` hides or locks fields (`FormOptions().setHidden(AddressField.RECIPIENT)`; `STREET_ADDRESS` is both of its lines) and drops countries from the picker (`blacklistRegion`).
- `countryName`, `fieldLabel` and `problemMessage` name things. The defaults are English, and the default country names cover the most common countries only, so pass your own to localise.
- `ignoredProblems` says which problems not to show. A record of a park needs no postal code; ignoring `MISSING_REQUIRED_FIELD` also drops the required-field marks.

Colours, shapes and type come from the caller's `MaterialTheme`.

## Saving

The form shows problems and does not report them, so a Save button runs the verifier itself, with a new `AddressProblems`:

```kotlin
val problems = AddressProblems()
verifier.verify(address, problems)
if (problems.isEmpty()) save(address)
```

The form does not scroll. It is a column as wide as it is given, so a screen puts it in something that scrolls.

A new page about this module alone goes here, numbered like every other document in the knowledge base. Knowledge that spans several modules goes in the shared sections instead.
