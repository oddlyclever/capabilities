package com.oddlyclever.wallet

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.GetCredentialUnsupportedException
import androidx.credentials.exceptions.NoCredentialException
import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertSame

/**
 * Pins how Credential Manager's refusals are read: each kind it can throw becomes the [WalletResult] that says what
 * happened, anything else is a failure that keeps the exception, and a request it cannot read is one too, not a throw.
 */
class CredentialManagerResultTest {

    @Test
    fun `a cancelled sheet is the user declining`() {
        val result = walletResultOf(GetCredentialCancellationException("cancelled"))
        assertEquals(WalletResult.Declined, result, "a cancellation was read as $result")
    }

    @Test
    fun `no credential is the wallet holding nothing that answers`() {
        val result = walletResultOf(NoCredentialException("none"))
        assertEquals(WalletResult.NoCredential, result, "NoCredentialException was read as $result")
    }

    @Test
    fun `an unsupported or unconfigured provider is a device with no wallet`() {
        for (e in listOf(GetCredentialUnsupportedException("unsupported"), GetCredentialProviderConfigurationException("no provider"))) {
            val result = walletResultOf(e)
            assertEquals(WalletResult.NotSupported(UnsupportedReason.NoWallet), result, "${e::class.simpleName} was read as $result")
        }
    }

    @Test
    fun `anything else is a failure that keeps the exception`() {
        val e = GetCredentialUnknownException("unknown")
        val failed = assertIs<WalletResult.Failed>(walletResultOf(e), "GetCredentialUnknownException was not a failure")
        assertSame(e, failed.cause, "the failure kept ${failed.cause}, not the exception thrown")
    }

    @Test
    fun `a request that is not JSON is a failure and is not thrown`() {
        var asked = false
        var outcome: Result<WalletResult>? = null
        val wallet = CredentialManagerWallet { asked = true; null }
        suspend { wallet.request("") }.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
        val result = outcome?.getOrThrow()
        val failed = assertIs<WalletResult.Failed>(result, "an empty request was read as $result")
        assertIs<IllegalArgumentException>(failed.cause, "the failure kept ${failed.cause}, not the refusal of the request")
        assertFalse(asked, "the activity was asked for though the request could not be shown")
    }
}
