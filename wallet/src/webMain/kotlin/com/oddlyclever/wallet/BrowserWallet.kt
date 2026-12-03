package com.oddlyclever.wallet

import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

/**
 * The browser's wallet: the W3C Digital Credentials API, `navigator.credentials.get({ digital })`.
 *
 * The page must be in a secure context and the call must follow a user gesture, such as a click, or the browser
 * refuses it. A browser without the API answers [WalletResult.NotSupported] with [UnsupportedReason.Browser].
 *
 * The response's `protocol` and `data` are written out as JSON, the same shape Credential Manager gives on Android,
 * so a verifier reads both alike.
 */
public class BrowserWallet : Wallet {

    override suspend fun request(requestJson: String): WalletResult {
        if (!digitalCredentialsAvailable()) return WalletResult.NotSupported(UnsupportedReason.Browser)
        // The browser's request cannot be withdrawn once its sheet is up, so this waits for the user either way.
        return suspendCoroutine { continuation ->
            getDigitalCredential(
                requestJson,
                onShared = { continuation.resume(WalletResult.Shared(it)) },
                onError = { name, message -> continuation.resume(walletResultOfDomError(name, message)) },
            )
        }
    }
}

private fun digitalCredentialsAvailable(): Boolean =
    js("typeof DigitalCredential !== 'undefined' && typeof navigator !== 'undefined' && !!navigator.credentials")

// One block of JavaScript, so it reads the same on js and wasmJs, whose bindings for promises differ. A browser
// resolving with no credential is read as an error of its own, as is a request that is not JSON.
private fun getDigitalCredential(
    requestJson: String,
    onShared: (String) -> Unit,
    onError: (String?, String) -> Unit,
): Unit = js(
    """{
    try {
        navigator.credentials.get({ digital: JSON.parse(requestJson) }).then(
            function (credential) {
                if (credential) onShared(JSON.stringify({ protocol: credential.protocol, data: credential.data }));
                else onError("EmptyResponse", "The browser answered with no credential");
            },
            function (error) { onError(error && error.name ? String(error.name) : null, String(error && error.message || error)); }
        );
    } catch (error) {
        onError(error && error.name ? String(error.name) : null, String(error && error.message || error));
    }
}"""
)
