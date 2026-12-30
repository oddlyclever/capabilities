package com.oddlyclever.wallet

/**
 * The platform's wallet, asked for a credential in the W3C Digital Credentials request format.
 *
 * The request and the response are JSON text, and both pass through untouched. Whoever builds the request, usually a
 * verifier's server, is also the one that can read the response, which is commonly encrypted to it; anything here
 * that parsed or re-encoded either would only be in the way. So this is the call and nothing more: no protocol, no
 * credential type and no verification, which belong to the verifier.
 *
 * Each platform has its own: [UnsupportedWallet] everywhere, and a Credential Manager wallet on Android and a browser
 * wallet on the web, constructed directly by code for that platform. A shared caller takes a [Wallet] and leaves the
 * choice to the code that knows the platform.
 */
public fun interface Wallet {

    /**
     * Asks the wallet for a credential and waits for the user to answer.
     *
     * @param requestJson a Digital Credentials request, `{"requests":[{"protocol":…,"data":…}, …]}`, offering one or
     *   more protocols, of which the wallet answers one.
     * @return what came of it. Every outcome is a [WalletResult]; only cancellation of the calling coroutine throws.
     *   Text a platform cannot read as a request is a [WalletResult.Failed].
     */
    public suspend fun request(requestJson: String): WalletResult
}

/**
 * A [Wallet] for a platform that has none this library can reach. It answers every request with
 * [WalletResult.NotSupported] and [reason], and shows the user nothing.
 */
public class UnsupportedWallet(private val reason: UnsupportedReason) : Wallet {
    override suspend fun request(requestJson: String): WalletResult = WalletResult.NotSupported(reason)
}
