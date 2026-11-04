package com.astroveda.app.data

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.compose.runtime.snapshotFlow
import com.astroveda.app.billing.OfferCatalog
import com.astroveda.app.billing.OfferFixtures
import com.astroveda.app.billing.OfferSnapshot
import com.astroveda.app.billing.PlanOption
import com.astroveda.app.billing.PremiumBillingSession
import com.astroveda.app.notif.TrialReminder
import com.astroveda.app.ui.premium.PremiumCopy
import com.astroveda.app.ui.premium.PremiumText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.time.Instant
import java.time.Period
import java.time.ZoneId
import java.util.UUID

/**
 * Google-Play-sourced subscription state for the Pushya Premium plan.
 *
 * Play is the source of truth: [refresh] queries Play's active purchases and
 * overwrites the local cache. The cache (SharedPreferences) only drives the UI
 * at cold start / while offline — it is never trusted over a successful Play
 * response.
 *
 * Debug (DEBUGGABLE) builds have no real Play product, so [plans] come from
 * [OfferFixtures], [subscribe] stubs a local success and [refresh] leaves the
 * cached stub state alone.
 */
object PremiumStore {

    const val PRODUCT_ID = "pushya_premium"
    const val BASE_PLAN_ID = "monthly"

    private const val PREFS = "pushya_premium"
    private const val KEY_PREMIUM = "is_premium"
    private const val KEY_OFFERS = "offers"
    private const val KEY_ACCOUNT_ID = "obfuscated_account_id"
    private const val KEY_PURCHASE_TOKEN = "purchase_token"
    private const val KEY_PURCHASE_BASE_PLAN = "purchase_base_plan_id"
    private const val KEY_PURCHASE_OFFER = "purchase_offer_id"
    private const val KEY_PENDING_BASE_PLAN = "pending_base_plan_id"
    private const val KEY_PENDING_OFFER = "pending_offer_id"
    private const val KEY_PENDING_TRIAL = "pending_trial"
    private const val KEY_PENDING_FIRST_CHARGE = "pending_first_charge"

    private val json = Json { ignoreUnknownKeys = true }
    private val offerListSerializer = ListSerializer(OfferSnapshot.serializer())

    private val _isPremium = MutableStateFlow(false)
    val isPremium: StateFlow<Boolean> = _isPremium.asStateFlow()

    private var playPremium = false
    private var granted = false

    private val _plans = MutableStateFlow<List<PlanOption>>(emptyList())

    /**
     * The plans the paywall offers, yearly first; empty until Play (or the
     * offers cached from its last answer) has described them.
     */
    val plans: StateFlow<List<PlanOption>> = _plans.asStateFlow()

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
        _plans.value = OfferCatalog.planOptions(if (debuggable) OfferFixtures.debugCatalog else cachedOffers(p))
        scope.launch {
            combine(_plans, snapshotFlow { AstroSettings.language }) { plans, lang ->
                PremiumCopy.upgradeHint(plans, PremiumText.forLanguage(lang))
            }.collect { _upgradeHint.value = it }
        }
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
     * - Also refreshes [plans] from ProductDetails when available.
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
                        completePending(snap)
                        session.acknowledge(snap.token)
                    }
                    session.queryOffers()?.let(::setOffers)
                    RefreshResult.Updated(premium)
                }
            }.getOrElse {
                Log.w(TAG, "refresh failed: ${it.message}")
                RefreshResult.Unavailable
            }
        }
    }

    /**
     * Opens the Play purchase sheet for [choice] (null: the `monthly` base
     * plan, as in 1.0); the outcome maps to [PremiumPurchaseResult]. When
     * Play no longer offers [choice] on the terms shown, nothing is charged,
     * [plans] are replaced with Play's current offers and the result is
     * [PremiumPurchaseResult.OfferChanged].
     */
    suspend fun subscribe(activity: Activity, choice: PlanOption?): PremiumPurchaseResult {
        if (debuggable) {
            recordPurchase("debug", chosen(choice), System.currentTimeMillis())
            setPlayPremium(true)
            persistPremium(true)
            return PremiumPurchaseResult.Success
        }
        val t = PremiumText.forLanguage(AstroSettings.language)
        return mutex.withLock {
            runCatching {
                PremiumBillingSession(activity).use { session ->
                    val connected = session.connect()
                    if (!connected) return@use PremiumPurchaseResult.Error(t.playUnavailable)
                    val earlier = pendingPlan()
                    rememberPending(chosen(choice))
                    val result = session.launchSubscriptionFlow(activity, choice, obfuscatedAccountId())
                    when (result) {
                        is PremiumBillingSession.FlowOutcome.Purchased -> {
                            recordPurchase(result.token, chosen(choice), result.purchaseTimeMillis)
                            session.acknowledge(result.token)
                            setPlayPremium(true)
                            persistPremium(true)
                            PremiumPurchaseResult.Success
                        }
                        is PremiumBillingSession.FlowOutcome.Pending -> PremiumPurchaseResult.Pending
                        is PremiumBillingSession.FlowOutcome.AlreadyOwned -> {
                            val purchases = session.querySubscriptions()
                                ?: return@use PremiumPurchaseResult.Error(t.playUnreachable)
                            if (PremiumGating.isPremium(purchases)) {
                                setPlayPremium(true)
                                persistPremium(true)
                                PremiumGating.needsAcknowledgement(purchases).forEach {
                                    completePending(it)
                                    session.acknowledge(it.token)
                                }
                                forgetPending()
                                PremiumPurchaseResult.Success
                            } else {
                                earlier?.let(::rememberPending)
                                PremiumPurchaseResult.Error(t.stillProcessing)
                            }
                        }
                        is PremiumBillingSession.FlowOutcome.OfferChanged -> {
                            restorePending(earlier)
                            setOffers(result.offers)
                            PremiumPurchaseResult.OfferChanged
                        }
                        is PremiumBillingSession.FlowOutcome.UserCancelled -> {
                            restorePending(earlier)
                            PremiumPurchaseResult.UserCancelled
                        }
                        is PremiumBillingSession.FlowOutcome.Error -> {
                            restorePending(earlier)
                            PremiumPurchaseResult.Error(result.message)
                        }
                    }
                }
            }.getOrElse {
                if (it is CancellationException) throw it
                Log.w(TAG, "subscribe failed: ${it.message}")
                PremiumPurchaseResult.Error(UserFacingErrors.localize(UserFacingErrors.PAYMENT_FAILED))
            }
        }
    }

    /**
     * Whether the Premium subscription is still set to renew (false once the
     * user has cancelled, even while it stays active); null when Play can't say.
     */
    suspend fun willRenew(): Boolean? {
        val ctx = appContext ?: return null
        if (debuggable) return null
        return mutex.withLock {
            runCatching {
                PremiumBillingSession(ctx).use { session ->
                    if (!session.connect()) return@use null
                    session.querySubscriptions()?.let(PremiumGating::willRenew)
                }
            }.getOrNull()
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

    private fun setOffers(offers: List<OfferSnapshot>) {
        _plans.value = OfferCatalog.planOptions(offers)
        prefs?.edit()?.putString(KEY_OFFERS, json.encodeToString(offerListSerializer, offers))?.apply()
    }

    private fun cachedOffers(p: SharedPreferences): List<OfferSnapshot> =
        p.getString(KEY_OFFERS, null)
            ?.let { runCatching { json.decodeFromString(offerListSerializer, it) }.getOrNull() }
            .orEmpty()

    private fun chosen(choice: PlanOption?): ChosenPlan = ChosenPlan(
        basePlanId = choice?.basePlanId ?: BASE_PLAN_ID,
        offerId = choice?.offerId,
        trial = choice?.trial,
        firstCharge = choice?.let { OfferCatalog.firstCharge(it).formattedPrice },
    )

    private fun recordPurchase(token: String, plan: ChosenPlan, purchaseTimeMillis: Long) {
        prefs?.edit()
            ?.putString(KEY_PURCHASE_TOKEN, token)
            ?.putString(KEY_PURCHASE_BASE_PLAN, plan.basePlanId)
            ?.putString(KEY_PURCHASE_OFFER, plan.offerId)
            ?.removePending()
            ?.apply()
        val ctx = appContext ?: return
        val trial = plan.trial ?: return
        val firstCharge = plan.firstCharge ?: return
        TrialReminder.schedule(
            ctx,
            OfferCatalog.trialEnd(Instant.ofEpochMilli(purchaseTimeMillis), trial, ZoneId.systemDefault()),
            firstCharge,
        )
    }

    private fun rememberPending(plan: ChosenPlan) {
        prefs?.edit()
            ?.putString(KEY_PENDING_BASE_PLAN, plan.basePlanId)
            ?.putString(KEY_PENDING_OFFER, plan.offerId)
            ?.putString(KEY_PENDING_TRIAL, plan.trial?.toString())
            ?.putString(KEY_PENDING_FIRST_CHARGE, plan.firstCharge)
            ?.apply()
    }

    private fun forgetPending() {
        prefs?.edit()?.removePending()?.apply()
    }

    private fun restorePending(plan: ChosenPlan?) {
        if (plan != null) rememberPending(plan) else forgetPending()
    }

    private fun pendingPlan(): ChosenPlan? {
        val p = prefs ?: return null
        val basePlanId = p.getString(KEY_PENDING_BASE_PLAN, null) ?: return null
        return ChosenPlan(
            basePlanId = basePlanId,
            offerId = p.getString(KEY_PENDING_OFFER, null),
            trial = p.getString(KEY_PENDING_TRIAL, null)?.let { runCatching { Period.parse(it) }.getOrNull() },
            firstCharge = p.getString(KEY_PENDING_FIRST_CHARGE, null),
        )
    }

    private fun SharedPreferences.Editor.removePending(): SharedPreferences.Editor =
        remove(KEY_PENDING_BASE_PLAN)
            .remove(KEY_PENDING_OFFER)
            .remove(KEY_PENDING_TRIAL)
            .remove(KEY_PENDING_FIRST_CHARGE)

    private fun completePending(purchase: PurchaseSnapshot) {
        val plan = pendingPlan() ?: return
        recordPurchase(purchase.token, plan, purchase.purchaseTimeMillis)
    }

    private fun obfuscatedAccountId(): String {
        prefs?.getString(KEY_ACCOUNT_ID, null)?.let { return it }
        val id = sha256Hex(UUID.randomUUID().toString())
        prefs?.edit()?.putString(KEY_ACCOUNT_ID, id)?.apply()
        return id
    }

    private const val TAG = "PremiumStore"
}

/** What was bought: saved at purchase, or held from opening the Play sheet until the purchase is recorded. */
private data class ChosenPlan(
    val basePlanId: String,
    val offerId: String?,
    val trial: Period?,
    val firstCharge: String?,
)

sealed class RefreshResult {
    data class Updated(val premium: Boolean) : RefreshResult()
    object Unavailable : RefreshResult()
}

/** Pure outcome of a subscribe attempt — kept trivial so UI code can map 1:1. */
sealed class PremiumPurchaseResult {
    object Success : PremiumPurchaseResult()
    object Pending : PremiumPurchaseResult()
    object UserCancelled : PremiumPurchaseResult()
    object OfferChanged : PremiumPurchaseResult()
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
    val autoRenewing: Boolean = true,
    val purchaseTimeMillis: Long = 0L,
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

    /** True iff an active [PremiumStore.PRODUCT_ID] subscription is still set to auto-renew. */
    fun willRenew(purchases: List<PurchaseSnapshot>): Boolean =
        purchases.any {
            PremiumStore.PRODUCT_ID in it.productIds &&
                it.state == PurchaseStateCode.PURCHASED &&
                it.autoRenewing
        }
}

/** Lower-case hex SHA-256 of [text] (64 characters). */
internal fun sha256Hex(text: String): String =
    MessageDigest.getInstance("SHA-256")
        .digest(text.toByteArray(Charsets.UTF_8))
        .joinToString("") { "%02x".format(it) }
