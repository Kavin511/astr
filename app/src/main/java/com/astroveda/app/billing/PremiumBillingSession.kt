package com.astroveda.app.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.PurchaseSnapshot
import com.astroveda.app.data.UserFacingErrors
import com.astroveda.app.ui.premium.PremiumText
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import java.io.Closeable
import kotlin.coroutines.resume

/**
 * One-shot Play Billing session for the Pushya Premium SUBS flow.
 *
 * A fresh [BillingClient] is created per session; [use] guarantees
 * `endConnection()` runs even when a coroutine is cancelled mid-flow.
 */
internal class PremiumBillingSession(private val context: Context) : Closeable {

    private var flowListenerDeferred: CompletableDeferred<FlowOutcome>? = null

    private val client: BillingClient = BillingClient.newBuilder(context)
        .setListener(PurchasesUpdatedListener { result, purchases ->
            val deferred = flowListenerDeferred ?: return@PurchasesUpdatedListener
            if (deferred.isCompleted) return@PurchasesUpdatedListener
            deferred.complete(mapFlowOutcome(result, purchases))
        })
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .build()

    suspend fun connect(): Boolean = withTimeoutOrNull(CONNECT_TIMEOUT_MS) { awaitSetup() } ?: false

    private suspend fun awaitSetup(): Boolean = suspendCancellableCoroutine { cont ->
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (!cont.isActive) return
                cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
            }

            override fun onBillingServiceDisconnected() {
                if (cont.isActive) cont.resume(false)
            }
        })
    }

    /** Active subscriptions, or null when Play could not answer (never "none owned"). */
    suspend fun querySubscriptions(): List<PurchaseSnapshot>? {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        val result = client.queryPurchasesAsync(params)
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            return null
        }
        return result.purchasesList.map { it.toSnapshot() }
    }

    /** Every offer Play returns for this user, or null when Play could not answer. */
    suspend fun queryOffers(): List<OfferSnapshot>? {
        val result = client.queryProductDetails(productQuery())
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) return null
        return result.productDetailsList?.firstOrNull()?.offerSnapshots().orEmpty()
    }

    /**
     * Launches the purchase of [choice], or of the `monthly` base plan when
     * [choice] is null. ProductDetails is re-queried, and the flow only starts
     * when Play still returns the chosen offer on the terms the user saw;
     * otherwise the fresh offers come back as [FlowOutcome.OfferChanged].
     */
    suspend fun launchSubscriptionFlow(
        activity: Activity,
        choice: PlanOption?,
        obfuscatedAccountId: String,
    ): FlowOutcome {
        val t = PremiumText.forLanguage(AstroSettings.language)
        val details = queryProduct() ?: return FlowOutcome.Error(t.subscriptionUnavailable)
        val fresh = details.offerSnapshots()
        val offer = if (choice == null) {
            fresh.firstOrNull { it.basePlanId == PremiumStore.BASE_PLAN_ID && it.offerId == null }
                ?: return FlowOutcome.Error(t.subscriptionUnavailable)
        } else {
            OfferCatalog.relaunchOffer(fresh, choice) ?: return FlowOutcome.OfferChanged(fresh)
        }

        val deferred = CompletableDeferred<FlowOutcome>()
        flowListenerDeferred = deferred

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offer.offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .setObfuscatedAccountId(obfuscatedAccountId)
            .build()
        val launch = client.launchBillingFlow(activity, flowParams)
        if (launch.responseCode != BillingClient.BillingResponseCode.OK) {
            return mapFlowOutcome(launch, null)
        }
        return deferred.await()
    }

    suspend fun acknowledge(purchaseToken: String) {
        if (purchaseToken.isBlank()) return
        val params = AcknowledgePurchaseParams.newBuilder()
            .setPurchaseToken(purchaseToken)
            .build()
        val result = client.acknowledgePurchase(params)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            Log.w("PremiumBilling", "acknowledge failed: ${result.responseCode}")
        }
    }

    override fun close() {
        client.endConnection()
    }

    // --- helpers --------------------------------------------------------------

    private suspend fun queryProduct(): ProductDetails? {
        val result = client.queryProductDetails(productQuery())
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) return null
        return result.productDetailsList?.firstOrNull()
    }

    private fun productQuery(): QueryProductDetailsParams =
        QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PremiumStore.PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                )
            )
            .build()

    private fun mapFlowOutcome(result: BillingResult, purchases: List<Purchase>?): FlowOutcome =
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val purchase = purchases?.firstOrNull()
                when {
                    purchase?.purchaseState == Purchase.PurchaseState.PURCHASED ->
                        FlowOutcome.Purchased(purchase.purchaseToken, purchase.purchaseTime)
                    purchase?.purchaseState == Purchase.PurchaseState.PENDING ->
                        FlowOutcome.Pending
                    else -> FlowOutcome.Error(PremiumText.forLanguage(AstroSettings.language).unconfirmed)
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> FlowOutcome.UserCancelled
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> FlowOutcome.AlreadyOwned
            else -> {
                Log.w("PremiumBilling", "purchase flow failed: code=${result.responseCode} ${result.debugMessage}")
                FlowOutcome.Error(UserFacingErrors.billing(result.responseCode))
            }
        }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 15_000L
    }

    sealed class FlowOutcome {
        data class Purchased(val token: String, val purchaseTimeMillis: Long) : FlowOutcome()
        object Pending : FlowOutcome()
        object UserCancelled : FlowOutcome()
        object AlreadyOwned : FlowOutcome()
        data class OfferChanged(val offers: List<OfferSnapshot>) : FlowOutcome()
        data class Error(val message: String) : FlowOutcome()
    }
}

private fun Purchase.toSnapshot(): PurchaseSnapshot =
    PurchaseSnapshot(
        productIds = products,
        state = purchaseState,
        acknowledged = isAcknowledged,
        token = purchaseToken,
        autoRenewing = isAutoRenewing,
    )

private fun ProductDetails.offerSnapshots(): List<OfferSnapshot> =
    subscriptionOfferDetails.orEmpty().map { offer ->
        OfferSnapshot(
            basePlanId = offer.basePlanId,
            offerId = offer.offerId,
            offerToken = offer.offerToken,
            tags = offer.offerTags,
            phases = offer.pricingPhases.pricingPhaseList.map { phase ->
                PhaseSnapshot(
                    priceMicros = phase.priceAmountMicros,
                    currencyCode = phase.priceCurrencyCode,
                    formattedPrice = phase.formattedPrice,
                    billingPeriod = phase.billingPeriod,
                    cycleCount = phase.billingCycleCount,
                    recurrenceMode = phase.recurrenceMode,
                )
            },
            isInstallment = offer.installmentPlanDetails != null,
        )
    }
