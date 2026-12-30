package com.oddlyclever.wallet

import android.app.Activity
import androidx.credentials.CredentialManager
import androidx.credentials.DigitalCredential
import androidx.credentials.ExperimentalDigitalCredentialApi
import androidx.credentials.GetCredentialRequest
import androidx.credentials.GetDigitalCredentialOption
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException

/**
 * The Android wallet: Credential Manager, asked with a digital credential option.
 *
 * Credential Manager shows its sheet over an activity, so this asks [activity] for the one in front each time it is
 * called rather than holding one, which would outlive it. The app supplies it however it tracks its activities; this
 * module depends on nothing that would track them for it.
 *
 * On a device whose Credential Manager comes from Google Play services, the app also depends on
 * `androidx.credentials:credentials-play-services-auth`; without it every request is [WalletResult.NotSupported].
 *
 * A request that is not a JSON object is a [WalletResult.Failed], and no sheet is shown.
 *
 * @param activity the activity in front, or null when there is none, which is a [WalletResult.Failed].
 */
public class CredentialManagerWallet(private val activity: () -> Activity?) : Wallet {

    @OptIn(ExperimentalDigitalCredentialApi::class)
    override suspend fun request(requestJson: String): WalletResult {
        // The option refuses text that is not a JSON object by throwing, which has to reach the caller as a result like
        // every other outcome.
        val option = try {
            GetDigitalCredentialOption(requestJson)
        } catch (e: IllegalArgumentException) {
            return WalletResult.Failed(e)
        }
        val context = activity()
            ?: return WalletResult.Failed(IllegalStateException("No activity is in front to show the wallet over"))
        return try {
            val request = GetCredentialRequest(listOf(option))
            when (val credential = CredentialManager.create(context).getCredential(context, request).credential) {
                is DigitalCredential -> WalletResult.Shared(credential.credentialJson)
                else -> WalletResult.Failed(IllegalStateException("The wallet answered with a ${credential.type} credential"))
            }
        } catch (e: GetCredentialException) {
            walletResultOf(e)
        }
    }
}

/** Credential Manager's refusal [e], as the [WalletResult] that says what happened. */
internal fun walletResultOf(e: GetCredentialException): WalletResult = when (e) {
    is GetCredentialCancellationException -> WalletResult.Declined
    is NoCredentialException -> WalletResult.NoCredential
    is GetCredentialUnsupportedException,
    is GetCredentialProviderConfigurationException -> WalletResult.NotSupported(UnsupportedReason.NoWallet)
    else -> WalletResult.Failed(e)
}
