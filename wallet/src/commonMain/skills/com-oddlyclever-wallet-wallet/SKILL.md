---
name: com-oddlyclever-wallet-wallet
description: >-
  Ask the platform's wallet for a digital credential (a mobile driving licence,
  an ID card, an age or other mdoc or OpenID4VP credential) in Kotlin
  Multiplatform, using the W3C Digital Credentials request format. Use instead
  of calling Android Credential Manager's GetDigitalCredentialOption or the
  browser's navigator.credentials.get({ digital }) by hand: one Wallet
  interface, CredentialManagerWallet on Android, BrowserWallet on JS and
  wasmJs, UnsupportedWallet elsewhere, and a WalletResult that tells a share,
  a user declining, no credential, no wallet and a failure apart. The request
  and response pass through as JSON text, untouched; building the request and
  verifying the response belong to the verifier, not this library.
license: Apache-2.0
metadata:
  version: "0.0.10"
  repository: https://github.com/oddlyclever/capabilities
---

# wallet

`com.oddlyclever.wallet:wallet`, package `com.oddlyclever.wallet`. Called from Kotlin only: there is no Swift or JavaScript surface.

## What it solves

Each platform reaches a wallet its own way: Credential Manager with a digital credential option on Android, the Digital Credentials API in a browser, and nothing an ordinary app can use elsewhere. Each also refuses in its own way. This module puts one call in front of them, `Wallet.request(requestJson)`, and reads every refusal into a `WalletResult`.

## How it is meant to be used

Construct the wallet for the platform in code for that platform, and pass it to shared code as a `Wallet`:

```kotlin
// androidMain
val wallet: Wallet = CredentialManagerWallet { activityInFront() }

// webMain, jsMain or wasmJsMain
val wallet: Wallet = BrowserWallet()

// iosMain, jvmMain
val wallet: Wallet = UnsupportedWallet(UnsupportedReason.Entitlement)
```

Then ask, and act on the result:

```kotlin
when (val result = wallet.request(requestJson)) {
    is WalletResult.Shared -> verifier.submit(result.responseJson)
    WalletResult.Declined -> { }
    WalletResult.NoCredential -> { }
    is WalletResult.NotSupported -> { }
    is WalletResult.Failed -> { }
}
```

## Mistakes that compile

- **Parsing or re-encoding the request or the response.** Both are the verifier's: the response is often encrypted to it, and re-encoding the request can change what the wallet shows. Pass the text through.
- **Holding an `Activity` in the lambda given to `CredentialManagerWallet`.** Return the one in front when called, or null; a captured activity outlives itself.
- **Calling `BrowserWallet.request` outside a user gesture,** such as on page load. The browser refuses it, and the refusal reads as `Failed` or `Declined`.
- **Treating `Declined` on the web as the user saying no.** Browsers answer the same way when the wallet had nothing to share, so a page cannot learn what a user holds.
- **Catching exceptions around `request`.** Every outcome is a `WalletResult`; only coroutine cancellation throws, and that should propagate.
