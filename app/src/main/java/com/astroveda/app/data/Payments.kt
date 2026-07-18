package com.astroveda.app.data

import android.app.Activity
import android.content.pm.ApplicationInfo
import com.astroveda.app.billing.PlayBillingProvider
import kotlinx.coroutines.delay

/**
 * Payment abstraction layer for AstroVeda.
 *
 * IMPORTANT — PRODUCTION NOTES:
 *
 * 1. Replace [StubPaymentProvider] with a real provider before shipping.
 *
 * 2. Provider choice — Google Play policy:
 *    Google Play generally REQUIRES the use of Google Play Billing for in-app
 *    digital goods and services distributed through the Play Store. Using a
 *    third-party payment SDK such as Razorpay for digital content (e.g. chat
 *    minutes) without Play Billing may violate the Play Developer Distribution
 *    Agreement and can result in app removal. Consult the current Play Billing
 *    policy (https://play.google.com/about/monetization-payments/payments/) and
 *    your legal team before choosing Razorpay for this use-case. Razorpay IS
 *    appropriate for physical goods / services outside the app, or for purchases
 *    made via your website / PWA.
 *
 * 3. Server-side verification:
 *    No client-side payment result should be trusted without server-side
 *    webhook / receipt verification. The [purchase] return value (paise credited)
 *    must ultimately come from your FastAPI backend after it verifies the payment
 *    signature with the provider, not from the device.
 */
interface PaymentProvider {

    /**
     * Initiate a purchase of a recharge pack worth [packPaise] paise.
     *
     * Returns [Result.success] with the paise amount actually credited on
     * success, or [Result.failure] with an exception describing the error.
     *
     * Implementations are responsible for launching the provider's payment UI
     * and waiting for the result before returning.
     */
    suspend fun purchase(packPaise: Int): Result<Int>
}

// --- Stub implementation -----------------------------------------------------

/**
 * Simulates a successful payment after a short network-style delay.
 *
 * Drop-in replacement for the real provider during development and UI testing.
 * Swap this with a concrete [PaymentProvider] backed by:
 *   - **Google Play Billing** (`com.android.billingclient:billing-ktx`) — required
 *     for digital in-app purchases on Play Store.
 *   - **Razorpay Android SDK** — suitable for physical goods, external web
 *     purchases, or use-cases explicitly exempt from Play Billing; verify policy
 *     before use (see interface KDoc above).
 */
class StubPaymentProvider : PaymentProvider {

    override suspend fun purchase(packPaise: Int): Result<Int> {
        // Simulate a ~1.5-second payment-gateway round-trip.
        delay(1_500L)
        return Result.success(packPaise)
    }
}

// --- Recharge packs ----------------------------------------------------------

/**
 * Canonical set of recharge denominations offered to users on [WalletScreen].
 *
 * Amounts are in PAISE (100 paise = ₹1). Adjust or source from the backend as
 * needed; keeping them here as a single source of truth avoids magic numbers
 * scattered across the UI.
 */
object RechargePacks {

    /** Recharge pack values in paise. Displayed on [WalletScreen]. */
    val PACKS: List<Int> = listOf(
        100 * 100,   // ₹100
        250 * 100,   // ₹250
        500 * 100,   // ₹500
        1_000 * 100, // ₹1,000
    )

    /**
     * Returns the Google Play in-app product ID for the given [paise] amount.
     *
     * Convention: `"recharge_"` followed by the whole-rupee amount.
     * Examples:
     *   - 10 000 paise (₹100)   → `"recharge_100"`
     *   - 25 000 paise (₹250)   → `"recharge_250"`
     *   - 50 000 paise (₹500)   → `"recharge_500"`
     *   - 1 00 000 paise (₹1000) → `"recharge_1000"`
     *
     * **Play Console setup:** create a one-time (non-subscription) in-app product
     * in Play Console for each pack, using exactly these IDs and setting the INR
     * price to the equivalent rupee amount. Activate each product before testing.
     */
    fun productId(paise: Int): String = "recharge_${paise / 100}"

    /**
     * Factory that returns the correct [PaymentProvider] for the build type.
     *
     * - **Debuggable builds** (local development, UI tests): returns [StubPaymentProvider]
     *   so purchases succeed immediately without requiring real Play products.
     * - **Non-debuggable builds** (release, internal track, production): returns
     *   [PlayBillingProvider] backed by real Google Play Billing.
     *
     * Usage in a Composable:
     * ```kotlin
     * val activity = LocalContext.current.findActivity()
     * val provider = remember(activity) { RechargePacks.paymentProvider(activity) }
     * ```
     */
    fun paymentProvider(activity: Activity): PaymentProvider {
        val isDebuggable =
            activity.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        return if (isDebuggable) StubPaymentProvider() else PlayBillingProvider(activity)
    }
}
