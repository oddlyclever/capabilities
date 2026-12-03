package com.oddlyclever.wallet

/**
 * A browser's refusal of `navigator.credentials.get`, read by its `DOMException` name. It lives in common code so
 * that every target's tests pin it, though only the web uses it.
 *
 * A browser does not say whether the user dismissed the sheet or had nothing to share: it is `NotAllowedError` either
 * way, so a page cannot learn what a user holds without their saying so.
 */
internal fun walletResultOfDomError(name: String?, message: String): WalletResult = when (name) {
    "NotAllowedError" -> WalletResult.Declined
    "NotSupportedError" -> WalletResult.NotSupported(UnsupportedReason.Browser)
    else -> WalletResult.Failed(IllegalStateException("${name ?: "Error"}: $message"))
}
