package com.astroveda.app.data

/**
 * Maps raw Firebase Auth / Play Billing failures to short, user-facing text.
 * Raw SDK messages are logged by the callers and never shown.
 */
object UserFacingErrors {

    const val VERIFICATION_FAILED = "Couldn't verify your number. Please try again."
    const val SOMETHING_WENT_WRONG = "Something went wrong. Please try again."
    const val PAYMENT_FAILED = "Payment couldn't be completed. Please try again."

    // Mirrors BillingClient.BillingResponseCode so this file stays SDK-free.
    private const val SERVICE_DISCONNECTED = -1
    private const val FEATURE_NOT_SUPPORTED = -2
    private const val SERVICE_UNAVAILABLE = 2
    private const val BILLING_UNAVAILABLE = 3
    private const val ITEM_UNAVAILABLE = 4
    private const val NETWORK_ERROR = 12

    fun auth(raw: String?, fallback: String = SOMETHING_WENT_WRONG): String {
        val m = raw.orEmpty()
        fun has(s: String) = m.contains(s, ignoreCase = true)
        return when {
            has("TOO_SHORT") -> "Phone number is too short. Include the full 10-digit number."
            has("TOO_LONG") -> "Phone number is too long. Use your 10-digit mobile number."
            has("INVALID_PHONE_NUMBER") || has("phone number provided is incorrect") ->
                "Invalid phone number. Please check and try again."
            has("code has expired") || has("SESSION_EXPIRED") ->
                "That code has expired. Tap Resend to get a new one."
            has("verification code") || has("INVALID_VERIFICATION_CODE") ->
                "That code isn't right. Check the SMS and try again."
            has("blocked all requests") || has("TOO_MANY_REQUESTS") ->
                "Too many attempts. Please wait a while and try again."
            has("quota") ->
                "We can't send codes right now. Please try again later or continue as a guest."
            has("not allowed") || has("not enabled") || has("CONFIGURATION_NOT_FOUND") ->
                "Phone sign-in isn't available for this number right now. Use 'Continue as guest' for now."
            has("not initialized") ->
                "Sign-in isn't available right now. Use 'Continue as guest' for now."
            has("network") -> "Network error. Check your connection and try again."
            else -> fallback
        }
    }

    fun billing(responseCode: Int): String = when (responseCode) {
        SERVICE_DISCONNECTED, SERVICE_UNAVAILABLE, NETWORK_ERROR ->
            "Couldn't reach Google Play. Check your connection and try again."
        BILLING_UNAVAILABLE ->
            "Google Play billing isn't available on this device or account."
        ITEM_UNAVAILABLE ->
            "Pushya Premium isn't available on this Google Play account right now."
        FEATURE_NOT_SUPPORTED ->
            "Subscriptions aren't supported here. Update the Play Store and try again."
        else -> PAYMENT_FAILED
    }
}
