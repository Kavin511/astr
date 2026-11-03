package com.astroveda.app.data

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.util.Log
import com.astroveda.app.billing.PremiumBillingSession
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Google-Play-sourced subscription state for the Pushya Premium plan.
 *
 * Play is the source of truth: [refresh] queries Play's active purchases and
 * overwrites the local cache. The cache (SharedPreferences) only drives the UI
 * at cold start / while offline — it is never trusted over a successful Play
 * response.
 *
 * Debug (DEBUGGABLE) builds have no real Play product, so [subscribe] stubs a
 * local success and [refresh] leaves the cached stub state alone.
 */
object PremiumStore {

    const val PRODUCT_ID = "pushya_premium"
    const val BASE_PLAN_ID = "monthly"
    const val FALLBACK_PRICE = "₹199/month (final price shown at checkout)"

    private const val PREFS = "pushya_premium"
    private const val KEY_PREMIUM = "is_premium"
    private const val KEY_PRICE = "cached_price"

    private val _isPremium = MutableStateFlow(false)
    val isPremium: StateFlow<Boolean> = _isPremium.asStateFlow()

    private var playPremium = false
    private var granted = false

    private val _localizedPrice = MutableStateFlow<String?>(null)
    val localizedPrice: StateFlow<String?> = _localizedPrice.asStateFlow()

    private val _upgradeHint = MutableStateFlow<String?>(null)

    /**
     * Short localized upgrade CTA hint for preview and tile surfaces, e.g.
     * "7 days free" when a trial is eligible, else the price ("₹999/year").
     * Null until the plans are known.
     */
    val upgradeHint: StateFlow<String?> = _upgradeHint.asStateFlow()

    private val mutex = Mutex()
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var prefs: SharedPreferences? = null
    private var appContext: Context? = null
    private var debuggable: Boolean = false

    fun init(context: Context) {
        val app = context.applicationContext
        appContext = app
        debuggable = (app.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        val p = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        setPlayPremium(p.getBoolean(KEY_PREMIUM, false))
        _localizedPrice.value = p.getString(KEY_PRICE, null)
        scope.launch { refresh() }
    }

    /** URL that opens Google Play's manage-subscription sheet for this plan. */
    fun managementUrl(packageName: String): String =
        "https://play.google.com/store/account/subscriptions?sku=$PRODUCT_ID&package=$packageName"

    /**
     * Query Play for active [PRODUCT_ID] purchases and update [isPremium].
     *
     * - In DEBUGGABLE builds this is a no-op: there is no Play product to
     *   query, and the stub value set by [subscribe] must survive.
     * - Any still-unacknowledged PURCHASED subscription is acknowledged here
     *   (required within 3 days or Play refunds).
     * - Also refreshes [localizedPrice] from ProductDetails when available.
     */
    suspend fun refresh(): RefreshResult {
        val ctx = appContext ?: return RefreshResult.Unavailable
        if (debuggable) return RefreshResult.Updated(playPremium)
        return mutex.withLock {
            runCatching {
                PremiumBillingSession(ctx).use { session ->
                    if (!session.connect()) return@use RefreshResult.Unavailable
                    val purchases = session.querySubscriptions() ?: return@use RefreshResult.Unavailable
                    val premium = PremiumGating.isPremium(purchases)
                    setPlayPremium(premium)
                    persistPremium(premium)
                    val unack = PremiumGating.needsAcknowledgement(purchases)
                    unack.forEach { snap ->
                        session.acknowledge(snap.token)
                    }
                    val price = session.fetchMonthlyPrice()
                    if (price != null) {
                        _localizedPrice.value = price
                        persistPrice(price)
                    }
                    RefreshResult.Updated(premium)
                }
            }.getOrElse {
                Log.w(TAG, "refresh failed: ${it.message}")
                RefreshResult.Unavailable
            }
        }
    }

    /** Opens the Play purchase sheet; outcome maps to [PremiumPurchaseResult]. */
    suspend fun subscribe(activity: Activity): PremiumPurchaseResult {
        if (debuggable) {
            setPlayPremium(true)
            persistPremium(true)
            return PremiumPurchaseResult.Success
        }
        return mutex.withLock {
            runCatching {
                PremiumBillingSession(activity).use { session ->
                    val connected = session.connect()
                    if (!connected) return@use PremiumPurchaseResult.Error("Google Play isn't available on this device.")
                    val result = session.launchSubscriptionFlow(activity)
                    when (result) {
                        is PremiumBillingSession.FlowOutcome.Purchased -> {
                            session.acknowledge(result.token)
                            setPlayPremium(true)
                            persistPremium(true)
                            PremiumPurchaseResult.Success
                        }
                        is PremiumBillingSession.FlowOutcome.Pending -> PremiumPurchaseResult.Pending
                        is PremiumBillingSession.FlowOutcome.AlreadyOwned -> {
                            val purchases = session.querySubscriptions()
                                ?: return@use PremiumPurchaseResult.Error("Couldn't reach Google Play. Try again.")
                            if (PremiumGating.isPremium(purchases)) {
                                setPlayPremium(true)
                                persistPremium(true)
                                PremiumGating.needsAcknowledgement(purchases).forEach {
                                    session.acknowledge(it.token)
                                }
                                PremiumPurchaseResult.Success
                            } else {
                                PremiumPurchaseResult.Error("Previous subscription is still processing. Try again shortly.")
                            }
                        }
                        is PremiumBillingSession.FlowOutcome.UserCancelled -> PremiumPurchaseResult.UserCancelled
                        is PremiumBillingSession.FlowOutcome.Error -> PremiumPurchaseResult.Error(result.message)
                    }
                }
            }.getOrElse {
                Log.w(TAG, "subscribe failed: ${it.message}")
                PremiumPurchaseResult.Error(UserFacingErrors.PAYMENT_FAILED)
            }
        }
    }

    /** Premium granted out-of-band (Remote Config reviewer/staff list), on top of Play. */
    fun setGranted(value: Boolean) {
        granted = value
        _isPremium.value = playPremium || granted
    }

    private fun setPlayPremium(value: Boolean) {
        playPremium = value
        _isPremium.value = playPremium || granted
    }

    private fun persistPremium(value: Boolean) {
        prefs?.edit()?.putBoolean(KEY_PREMIUM, value)?.apply()
    }

    private fun persistPrice(value: String) {
        prefs?.edit()?.putString(KEY_PRICE, value)?.apply()
    }

    private const val TAG = "PremiumStore"
}

sealed class RefreshResult {
    data class Updated(val premium: Boolean) : RefreshResult()
    object Unavailable : RefreshResult()
}

/** Pure outcome of a subscribe attempt — kept trivial so UI code can map 1:1. */
sealed class PremiumPurchaseResult {
    object Success : PremiumPurchaseResult()
    object Pending : PremiumPurchaseResult()
    object UserCancelled : PremiumPurchaseResult()
    data class Error(val message: String) : PremiumPurchaseResult()
}

/**
 * Testable, Play-SDK-free view of a purchase. Lets JVM tests exercise the
 * mapping without constructing framework [com.android.billingclient.api.Purchase]
 * objects reflectively.
 */
data class PurchaseSnapshot(
    val productIds: List<String>,
    val state: Int,
    val acknowledged: Boolean,
    val token: String = "",
)

/** Mirrors `Purchase.PurchaseState` constants so the gating logic stays decoupled. */
object PurchaseStateCode {
    const val PURCHASED = 1
    const val PENDING = 2
    const val UNSPECIFIED = 0
}

object PremiumGating {

    /**
     * True iff the user has an active [PremiumStore.PRODUCT_ID] subscription.
     * PENDING purchases don't count — Play hasn't confirmed payment yet.
     */
    fun isPremium(purchases: List<PurchaseSnapshot>): Boolean =
        purchases.any {
            PremiumStore.PRODUCT_ID in it.productIds &&
                it.state == PurchaseStateCode.PURCHASED
        }

    /** True when [uid] appears in the comma-separated Remote Config grant list. */
    fun isGranted(uid: String?, grantList: String): Boolean =
        !uid.isNullOrBlank() && grantList.split(',').any { it.trim() == uid }

    /** The subset that must be acknowledged within 3 days or Play auto-refunds. */
    fun needsAcknowledgement(purchases: List<PurchaseSnapshot>): List<PurchaseSnapshot> =
        purchases.filter {
            PremiumStore.PRODUCT_ID in it.productIds &&
                it.state == PurchaseStateCode.PURCHASED &&
                !it.acknowledged
        }
}
