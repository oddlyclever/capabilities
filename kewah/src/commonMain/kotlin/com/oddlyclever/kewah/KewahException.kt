package com.oddlyclever.kewah

/**
 * The one failure kewah reports: serialised input that is truncated or malformed, or an argument outside what a
 * bitmap can hold.
 *
 * The message says what was wrong. When the failure is in serialised input, [offset] is the position in the source
 * array where reading failed; otherwise it is `null`.
 */
public class KewahException(
    message: String,
    /** The position in the serialised input where reading failed, or `null` when the failure is not in input. */
    public val offset: Int? = null,
    cause: Throwable? = null,
) : Exception(message, cause)
