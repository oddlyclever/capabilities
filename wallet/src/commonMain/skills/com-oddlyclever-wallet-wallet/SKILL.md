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

// iosMain: Apple's wallet API needs an entitlement
val wallet: Wallet = UnsupportedWallet(UnsupportedReason.Entitlement)

// jvmMain: there is no desktop wallet to ask
val wallet: Wallet = UnsupportedWallet(UnsupportedReason.NoWallet)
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

## Invariants and traps

- **Parsing or re-encoding the request or the response.** Both are the verifier's: the response is often encrypted to it, and re-encoding the request can change what the wallet shows. Pass the text through.
- **Holding an `Activity` in the lambda given to `CredentialManagerWallet`.** Return the one in front when called, or null; a captured activity outlives itself.
- **Calling `BrowserWallet.request` outside a user gesture,** such as on page load. The browser refuses it, and the refusal reads as `Failed` or `Declined`.
- **Treating `Declined` on the web as the user saying no.** Browsers answer the same way when the wallet had nothing to share, so a page cannot learn what a user holds.
- **Catching exceptions around `request`.** Every outcome is a `WalletResult`, a request that is not JSON included, which is `Failed`; only coroutine cancellation throws, and that should propagate.
- **Leaving out `androidx.credentials:credentials-play-services-auth`.** On a device whose Credential Manager comes from Google Play services, every request without it is `NotSupported`, which looks like a device with no wallet. The app brings it, not this library.

## What moved, and what it used to be called

**After 0.0.10, a request that is empty or not a JSON object is `Failed` on Android.** In 0.0.10, the first release, `CredentialManagerWallet` threw `IllegalArgumentException` for it. Nothing has been renamed or moved.

The call is `Wallet.request(requestJson)`, and the platforms' own types, such as `GetDigitalCredentialOption` and the browser's `DigitalCredential`, do not appear in its API. There is no `expect` class or factory that picks the wallet for the platform.

## What it is not for

Building the request, or verifying or decrypting the response: both are the verifier's. Saving a credential into a wallet, passkeys, passwords, payments, and wallet passes such as tickets or loyalty cards. A wallet on iOS or a desktop, where it only answers that there is none.
