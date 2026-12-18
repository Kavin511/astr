package com.astroveda.app.data

import com.android.billingclient.api.BillingClient.BillingResponseCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class UserFacingErrorsTest {

    @Test
    fun regionBlockedSmsShowsGuestHint() {
        val raw = "This operation is not allowed. This may be because the given sign-in provider is " +
            "disabled for this Firebase project. [ SMS unable to be sent until this region enabled by the app developer. ]"
        val msg = UserFacingErrors.auth(raw, fallback = UserFacingErrors.VERIFICATION_FAILED)
        assertEquals(
            "Phone sign-in isn't available right now. You don't need an account — tap 'Continue as guest'.",
            msg,
        )
    }

    @Test
    fun smsWithoutBillingShowsGuestHint() {
        val raw = "An internal error has occurred. [ BILLING_NOT_ENABLED ]"
        assertEquals(
            "Phone sign-in isn't available right now. You don't need an account — tap 'Continue as guest'.",
            UserFacingErrors.auth(raw, fallback = UserFacingErrors.VERIFICATION_FAILED),
        )
    }

    @Test
    fun wrongAndExpiredCodesAreDistinguished() {
        assertEquals(
            "That code isn't right. Check the SMS and try again.",
            UserFacingErrors.auth("The verification code from SMS/TOTP is invalid. Please check and enter the correct verification code again."),
        )
        assertEquals(
            "That code has expired. Tap Resend to get a new one.",
            UserFacingErrors.auth("The sms code has expired. Please re-send the verification code to try again."),
        )
    }

    @Test
    fun throttlingQuotaAndNetworkAreMapped() {
        assertEquals(
            "Too many attempts. Please wait a while and try again.",
            UserFacingErrors.auth("We have blocked all requests from this device due to unusual activity. Try again later."),
        )
        assertEquals(
            "We can't send codes right now. Please try again later or continue as a guest.",
            UserFacingErrors.auth("This project's quota for this operation has been exceeded."),
        )
        assertEquals(
            "Network error. Check your connection and try again.",
            UserFacingErrors.auth("A network error (such as timeout, interrupted connection or unreachable host) has occurred."),
        )
    }

    @Test
    fun unknownAuthErrorNeverLeaksRawText() {
        val raw = "INTERNAL_ERROR: some internal stack detail"
        assertEquals(UserFacingErrors.SOMETHING_WENT_WRONG, UserFacingErrors.auth(raw))
        assertEquals(
            UserFacingErrors.VERIFICATION_FAILED,
            UserFacingErrors.auth(raw, fallback = UserFacingErrors.VERIFICATION_FAILED),
        )
        assertEquals(UserFacingErrors.SOMETHING_WENT_WRONG, UserFacingErrors.auth(null))
    }

    @Test
    fun billingCodesMatchSdkConstants() {
        assertEquals(
            "JeeveAstro Premium isn't available on this Google Play account right now.",
            UserFacingErrors.billing(BillingResponseCode.ITEM_UNAVAILABLE),
        )
        val unreachable = "Couldn't reach Google Play. Check your connection and try again."
        assertEquals(unreachable, UserFacingErrors.billing(BillingResponseCode.SERVICE_DISCONNECTED))
        assertEquals(unreachable, UserFacingErrors.billing(BillingResponseCode.SERVICE_UNAVAILABLE))
        assertEquals(unreachable, UserFacingErrors.billing(BillingResponseCode.NETWORK_ERROR))
        assertEquals(
            "Google Play billing isn't available on this device or account.",
            UserFacingErrors.billing(BillingResponseCode.BILLING_UNAVAILABLE),
        )
        assertEquals(
            "Subscriptions aren't supported here. Update the Play Store and try again.",
            UserFacingErrors.billing(BillingResponseCode.FEATURE_NOT_SUPPORTED),
        )
    }

    @Test
    fun messagesFollowTheAppLanguage() {
        val raw = "The verification code from SMS/TOTP is invalid."
        assertEquals(
            "यह कोड सही नहीं है। SMS देखकर फिर से कोशिश करें।",
            UserFacingErrors.auth(raw, UserFacingErrors.SOMETHING_WENT_WRONG, AstroSettings.Language.HINDI),
        )
        assertEquals(
            "உங்கள் எண்ணைச் சரிபார்க்க முடியவில்லை. மீண்டும் முயற்சிக்கவும்.",
            UserFacingErrors.auth("INTERNAL_ERROR", UserFacingErrors.VERIFICATION_FAILED, AstroSettings.Language.TAMIL),
        )
        assertEquals(
            "Google Play ಅನ್ನು ತಲುಪಲಾಗಲಿಲ್ಲ. ಸಂಪರ್ಕವನ್ನು ಪರಿಶೀಲಿಸಿ ಮತ್ತೆ ಪ್ರಯತ್ನಿಸಿ.",
            UserFacingErrors.billing(BillingResponseCode.NETWORK_ERROR, AstroSettings.Language.KANNADA),
        )
    }

    @Test
    fun everyConstantLocalizesAndOtherTextPassesThrough() {
        val constants = listOf(
            UserFacingErrors.VERIFICATION_FAILED,
            UserFacingErrors.SOMETHING_WENT_WRONG,
            UserFacingErrors.PAYMENT_FAILED,
            UserFacingErrors.SIGNED_OUT,
        )
        for (lang in AstroSettings.Language.entries) {
            val localized = constants.map { UserFacingErrors.localize(it, lang) }
            assertEquals(lang.name, constants.size, localized.toSet().size)
            if (lang == AstroSettings.Language.ENGLISH) assertEquals(constants, localized)
            else localized.forEach { assertFalse("${lang.name}: $it", it in constants) }
        }
        val custom = "Your Pushya Premium is active."
        assertEquals(custom, UserFacingErrors.localize(custom, AstroSettings.Language.MARATHI))
        assertEquals(custom, UserFacingErrors.auth("INTERNAL", custom, AstroSettings.Language.MARATHI))
    }

    @Test
    fun unknownBillingCodeIsGenericAndHasNoCodeNumber() {
        val msg = UserFacingErrors.billing(BillingResponseCode.DEVELOPER_ERROR)
        assertEquals(UserFacingErrors.PAYMENT_FAILED, msg)
        assertFalse(msg.contains("code"))
    }
}
