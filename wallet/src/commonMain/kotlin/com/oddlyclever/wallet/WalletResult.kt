package com.oddlyclever.wallet

/**
 * What came of a [Wallet.request]. A wallet either shares, or says why it did not, and the reasons are kept apart
 * because a caller treats them differently: a user who declined may be asked again later, a device with no wallet
 * should not be.
 */
public sealed interface WalletResult {

    /**
     * The wallet shared a credential.
     *
     * @property responseJson the wallet's response, `{"protocol":…,"data":…}`, as the platform gave it. `protocol` is
     *   the one of the request's protocols the wallet answered, and `data` is that protocol's response, often
     *   encrypted to the verifier.
     */
    public data class Shared(public val responseJson: String) : WalletResult

    /** The user dismissed the wallet's sheet. On the web this also covers a wallet with nothing to offer, as browsers do not say which. */
    public data object Declined : WalletResult

    /** The wallet holds nothing that answers the request. Only Android tells this apart from [Declined]. */
    public data object NoCredential : WalletResult

    /** There is no wallet to ask, for [reason]. */
    public data class NotSupported(public val reason: UnsupportedReason) : WalletResult

    /** Something went wrong that is none of the above, as [cause]. Asking again may work. */
    public data class Failed(public val cause: Throwable) : WalletResult
}

/** Why [WalletResult.NotSupported]: what a caller would have to change for there to be a wallet. */
public enum class UnsupportedReason {
    /** The browser has no Digital Credentials API. */
    Browser,

    /** The platform has one, but an app needs an entitlement from the platform's vendor to use it, as on iOS. */
    Entitlement,

    /** The device has no wallet, or nothing that provides credentials to the platform's API. */
    NoWallet,
}
