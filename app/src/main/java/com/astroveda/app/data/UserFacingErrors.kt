package com.astroveda.app.data

/**
 * Maps raw Firebase Auth / Play Billing failures to short, user-facing text
 * in the app language. Raw SDK messages are logged by the callers and never
 * shown. The constants are the English texts and double as keys: pass one as
 * a fallback, or through [localize], to get it in the app language.
 */
object UserFacingErrors {

    const val VERIFICATION_FAILED = "Couldn't verify your number. Please try again."
    const val SOMETHING_WENT_WRONG = "Something went wrong. Please try again."
    const val PAYMENT_FAILED = "Payment couldn't be completed. Please try again."
    const val SIGNED_OUT = "You're signed out — sign in again to continue."

    // Mirrors BillingClient.BillingResponseCode so this file stays SDK-free.
    private const val SERVICE_DISCONNECTED = -1
    private const val FEATURE_NOT_SUPPORTED = -2
    private const val SERVICE_UNAVAILABLE = 2
    private const val BILLING_UNAVAILABLE = 3
    private const val ITEM_UNAVAILABLE = 4
    private const val NETWORK_ERROR = 12

    fun auth(raw: String?, fallback: String = SOMETHING_WENT_WRONG): String =
        auth(raw, fallback, AstroSettings.language)

    fun billing(responseCode: Int): String = billing(responseCode, AstroSettings.language)

    /** [message] in the app language when it is one of the constants above; any other text unchanged. */
    fun localize(message: String): String = localize(message, AstroSettings.language)

    internal fun auth(raw: String?, fallback: String, lang: AstroSettings.Language): String {
        val t = ErrorText.forLanguage(lang)
        val m = raw.orEmpty()
        fun has(s: String) = m.contains(s, ignoreCase = true)
        return when {
            has("TOO_SHORT") -> t.phoneTooShort
            has("TOO_LONG") -> t.phoneTooLong
            has("INVALID_PHONE_NUMBER") || has("phone number provided is incorrect") -> t.phoneInvalid
            has("code has expired") || has("SESSION_EXPIRED") -> t.codeExpired
            has("verification code") || has("INVALID_VERIFICATION_CODE") -> t.codeWrong
            has("blocked all requests") || has("TOO_MANY_REQUESTS") -> t.tooManyAttempts
            has("quota") -> t.smsQuota
            has("not allowed") || has("not enabled") || has("CONFIGURATION_NOT_FOUND") ||
                has("BILLING_NOT_ENABLED") -> t.phoneSignInUnavailable
            has("not initialized") -> t.signInUnavailable
            has("network") -> t.network
            else -> localize(fallback, lang)
        }
    }

    internal fun billing(responseCode: Int, lang: AstroSettings.Language): String {
        val t = ErrorText.forLanguage(lang)
        return when (responseCode) {
            SERVICE_DISCONNECTED, SERVICE_UNAVAILABLE, NETWORK_ERROR -> t.playUnreachable
            BILLING_UNAVAILABLE -> t.billingUnavailable
            ITEM_UNAVAILABLE -> t.premiumUnavailable
            FEATURE_NOT_SUPPORTED -> t.subscriptionsUnsupported
            else -> t.paymentFailed
        }
    }

    internal fun localize(message: String, lang: AstroSettings.Language): String {
        val t = ErrorText.forLanguage(lang)
        return when (message) {
            VERIFICATION_FAILED -> t.verificationFailed
            SOMETHING_WENT_WRONG -> t.somethingWentWrong
            PAYMENT_FAILED -> t.paymentFailed
            SIGNED_OUT -> t.signedOut
            else -> message
        }
    }
}
