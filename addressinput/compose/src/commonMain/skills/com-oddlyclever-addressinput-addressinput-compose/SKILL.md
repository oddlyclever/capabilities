---
name: com-oddlyclever-addressinput-addressinput-compose
description: >-
  A ready-made address form for Compose Multiplatform, Material 3: a country
  dropdown, then the street, city, state or province and postal code fields that
  country uses, in its order, under the names it uses (State and ZIP Code,
  Province and Postal Code, Prefecture), with the states or provinces as a menu
  and each field checked as it is typed. For a shipping, billing, checkout or
  profile address screen, instead of writing the text fields and a switch on the
  country. Fields can be hidden or locked, countries left out, and every label
  and message translated. Not an address search or autocomplete.
license: Apache-2.0
metadata:
  version: "0.0.11"
  repository: https://github.com/oddlyclever/capabilities
---

# addressinput-compose

`com.oddlyclever.addressinput:addressinput-compose`, package `com.oddlyclever.addressinput.compose`. Called from Kotlin only: there is no Swift or JavaScript surface. JVM, Android, iOS, JS, wasmJs and macOS arm64.

## What it solves

An address form has to change with the country: which fields there are, their order, what they are called and what is valid in them. `AddressInputForm` is that form, in the app's own Material 3 theme, over the rules in `com.oddlyclever.addressinput:addressinput`, which it brings with it.

## How it is meant to be used

The caller holds the address, and the form hands back a new one at every change:

```kotlin
var address by remember { mutableStateOf(AddressData.builder().setCountry("CA").build()) }
val verifier = remember(clientData) { StandardAddressVerifier(FieldVerifier(clientData)) }
val formOptions = remember { FormOptions().setHidden(AddressField.ORGANIZATION).createSnapshot() }

AddressInputForm(
    address = address,
    onAddressChanged = { address = it },
    clientData = clientData,
    verifier = verifier,
    formOptions = formOptions,
)
```

`clientData` is `ClientData(CacheData(myAddressHttpClient))`, one for the app: the states and the postal-code rules are fetched through the app's own HTTP client.

To translate it, pass `countryName`, `fieldLabel` and `problemMessage`. To leave a problem unshown, put it in `ignoredProblems`: a form that may be saved half filled ignores `AddressProblemType.MISSING_REQUIRED_FIELD`, which also takes away the asterisks.

## Invariants and traps

**Choosing another country empties the other fields.** They mean something else there. Keep the old address in `onAddressChanged` if it should come back.

**The form shows problems and does not report them.** There is no "is valid" callback, so a Save button runs the verifier itself, with a new `AddressProblems`:

```kotlin
val problems = AddressProblems()
verifier.verify(address, problems)
if (problems.isEmpty()) save(address)
```

**Create `clientData`, `verifier` and `formOptions` once**, outside the composable or in `remember`. A `CacheData` made again at each recomposition has nothing in it, so the same data is fetched at every edit, and a new `formOptions` sorts the countries again.

**An address with no country shows a generic set of fields** and an empty picker. Give it a country to start with, upper case.

**The default names are English, and cover the commonest countries only.** Any other shows as its two-letter code until `countryName` is given.

**State or province is a menu only once its list has loaded**, and a plain text field until then or offline. The menu sets the key, `ON`, where the text field takes what is typed.

**Hide or lock the street as `AddressField.STREET_ADDRESS`**, which is both of its lines.

**It does not scroll.** It is a `Column` as wide as it is given, so a screen puts it in something that scrolls.

## What moved, and what it used to be called

This is the first release. It is not `AddressWidget`, the Android view in Google's Java library: there is no widget to construct and no `getAddressData()` to call, since the address is the caller's state.

## What it is not for

Finding an address by typing part of it, or on a map. Forms in another design system: only its colours, shapes and type can be changed, through `MaterialTheme`. Phone numbers, names or payment details.
