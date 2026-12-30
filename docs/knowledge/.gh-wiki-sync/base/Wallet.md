# wallet

The full documentation of [`wallet`](https://github.com/oddlyclever/capabilities/blob/HEAD/wallet/README.md): one call that asks the platform's wallet for a digital credential, in the W3C Digital Credentials request format, and hands back its response untouched. Its README covers installing it and a first use, and its KDoc is the API reference; this section covers the rest.

## What each platform does

| Platform | Wallet | What it asks |
|---|---|---|
| Android | `CredentialManagerWallet` | Credential Manager, with one `GetDigitalCredentialOption` carrying the request as given. Its sheet is shown over the activity the app supplies. |
| JS, wasmJs | `BrowserWallet` | `navigator.credentials.get({ digital: request })`, in a secure context and after a user gesture. |
| iOS | `UnsupportedWallet` | Nothing yet. Apple's wallet API for apps needs an entitlement Apple grants, so `UnsupportedReason.Entitlement` is the honest answer until it is used. |
| JVM | `UnsupportedWallet` | Nothing: there is no desktop wallet API. |

## What a refusal becomes

| What happened | Android | Browser | `WalletResult` |
|---|---|---|---|
| The user dismissed the sheet | `GetCredentialCancellationException` | `NotAllowedError` | `Declined` |
| The wallet held nothing that answers | `NoCredentialException` | `NotAllowedError`, as browsers do not say | `NoCredential` on Android, `Declined` in a browser |
| No wallet or provider | `GetCredentialUnsupportedException`, `GetCredentialProviderConfigurationException` | no `DigitalCredential`, or `NotSupportedError` | `NotSupported` |
| The request is not a JSON object | `IllegalArgumentException` from `GetDigitalCredentialOption`, before any sheet | `SyntaxError` for text that is not JSON | `Failed`, keeping the error |
| Anything else | any other `GetCredentialException` | any other error | `Failed`, keeping the error |

The request and the response are JSON text. On both platforms the response is `{"protocol":…,"data":…}`: Credential Manager's `credentialJson` on Android, and the browser's `DigitalCredential` written out as JSON on the web.

## Why it is built this way

- **Dependency-free.** The core depends on the standard library, and on Android on Credential Manager itself, so a library can take it without taking anything else, and a project can carry a copy of it. A part that needs another module, such as one that finds the activity in front by itself, belongs in a part of its own.
- **The text passes through.** Whoever builds the request reads the response, which is usually encrypted to them. Anything here that parsed either would tie the module to a protocol and could only get in the way.
- **One block of JavaScript.** Kotlin's bindings for promises differ between js and wasmJs, so the browser call is written once in JavaScript and shared by both, with no browser library.

## What is not verified yet

The refusal mapping is pinned by tests, but no call has yet been made against a real wallet on a device or in a browser. Which `DOMException` each browser raises for a dismissed sheet, and which Android versions need Play services' Credential Manager for digital credentials, are taken from the platforms' documentation and are unconfirmed.

A new page about this module alone goes here, numbered like every other document in the knowledge base. Knowledge that spans several modules goes in the shared sections instead.
