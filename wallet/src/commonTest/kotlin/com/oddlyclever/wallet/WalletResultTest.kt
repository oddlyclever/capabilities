package com.oddlyclever.wallet

import kotlin.coroutines.Continuation
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.coroutines.startCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Pins what the common code answers: an [UnsupportedWallet] says why it cannot share, and a browser's refusal is read
 * by the name of its `DOMException`, the only part of it a browser reliably sets.
 */
class WalletResultTest {

    @Test
    fun `an unsupported wallet answers not supported with its reason`() {
        for (reason in UnsupportedReason.entries) {
            val result = completed { UnsupportedWallet(reason).request("""{"requests":[]}""") }
            assertEquals(WalletResult.NotSupported(reason), result, "UnsupportedWallet($reason) answered $result")
        }
    }

    @Test
    fun `a browser's NotAllowedError is the user declining`() {
        val result = walletResultOfDomError("NotAllowedError", "The user dismissed the dialog")
        assertEquals(WalletResult.Declined, result, "NotAllowedError was read as $result")
    }

    @Test
    fun `a browser's NotSupportedError is a browser without the API`() {
        val result = walletResultOfDomError("NotSupportedError", "No digital credential support")
        assertEquals(WalletResult.NotSupported(UnsupportedReason.Browser), result, "NotSupportedError was read as $result")
    }

    @Test
    fun `any other error is a failure that keeps the error's name and message`() {
        for (name in listOf("SecurityError", "AbortError", "TypeError", null)) {
            val result = walletResultOfDomError(name, "something happened")
            val failed = assertIs<WalletResult.Failed>(result, "$name was read as $result")
            assertEquals(
                "${name ?: "Error"}: something happened",
                failed.cause.message,
                "$name kept the message ${failed.cause.message}",
            )
        }
    }

    /** Runs [block], which must not suspend, and returns what it returned. */
    private fun <T> completed(block: suspend () -> T): T {
        var outcome: Result<T>? = null
        block.startCoroutine(Continuation(EmptyCoroutineContext) { outcome = it })
        return checkNotNull(outcome) { "the block suspended" }.getOrThrow()
    }
}
