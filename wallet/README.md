# wallet

Asks the platform's wallet for a digital credential, such as a mobile driving licence or an ID card, in the W3C Digital Credentials request format, and hands back the wallet's response untouched. It is the call and nothing more: building the request and verifying the response are the verifier's.

**Targets:** JVM · Android · iOS (arm64, simulator) · JS · wasmJs. A wallet answers on Android and in a browser; on iOS and the JVM there is `UnsupportedWallet`.

**Not yet tried against a real wallet,** on a device or in a browser: how each refusal is read is pinned by tests and taken from the platforms' documentation. Try it with your verifier before relying on it.

## Install

```kotlin
implementation("com.oddlyclever.wallet:wallet:0.0.10")
```

It depends on nothing but the standard library, and on Android on `androidx.credentials:credentials`. On a device whose Credential Manager comes from Google Play services, the app also depends on `androidx.credentials:credentials-play-services-auth`.

## Use

```kotlin
// Android: Credential Manager, shown over the activity in front.
val wallet: Wallet = CredentialManagerWallet { currentActivity }

// A browser: the Digital Credentials API. Call it from a click, in a secure context.
val wallet: Wallet = BrowserWallet()

// Anywhere else: an honest no.
val wallet: Wallet = UnsupportedWallet(UnsupportedReason.NoWallet)

when (val result = wallet.request(requestJson)) {
    is WalletResult.Shared -> sendToVerifier(result.responseJson)
    WalletResult.Declined -> showAskAgainLater()
    WalletResult.NoCredential -> showOtherWays()
    is WalletResult.NotSupported -> hideTheWalletButton()
    is WalletResult.Failed -> showTryAgain()
}
```

`requestJson` is `{"requests":[{"protocol":…,"data":…}, …]}`, usually built by the verifier's server, and `responseJson` is `{"protocol":…,"data":…}` on every platform. Every outcome is a `WalletResult`; only cancelling the calling coroutine throws.

## Documentation

The full documentation is in the module's section of the [knowledge base](../docs/knowledge/wallet/README.md), which is mirrored to the repository's wiki.

## For coding agents

The module ships an [Agent Skill](https://agentskills.io/specification), `com-oddlyclever-wallet-wallet`, for the agents of projects that depend on it: what the library is for, how it's meant to be called, and the mistakes that compile. It is written at [src/commonMain/skills/com-oddlyclever-wallet-wallet/SKILL.md](src/commonMain/skills/com-oddlyclever-wallet-wallet/SKILL.md) and published inside every sources jar, at `commonMain/skills/com-oddlyclever-wallet-wallet/`.
