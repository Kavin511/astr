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
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.PurchaseSnapshot
import com.astroveda.app.data.UserFacingErrors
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

    /** Localized recurring price for the `monthly` base plan, or null if unavailable. */
    suspend fun fetchMonthlyPrice(): String? {
        val details = queryProduct() ?: return null
        val offer = pickMonthlyOffer(details) ?: return null
        return offer.pricingPhases.pricingPhaseList.lastOrNull()?.formattedPrice
    }

    suspend fun launchSubscriptionFlow(activity: Activity): FlowOutcome {
        val details = queryProduct()
            ?: return FlowOutcome.Error("Subscription isn't available right now.")
        val offer = pickMonthlyOffer(details)
            ?: return FlowOutcome.Error("No monthly plan is configured for this account.")

        val deferred = CompletableDeferred<FlowOutcome>()
        flowListenerDeferred = deferred

        val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
            .setOfferToken(offer.offerToken)
            .build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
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
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PremiumStore.PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                )
            )
            .build()
        val result = client.queryProductDetails(params)
        if (result.billingResult.responseCode != BillingClient.BillingResponseCode.OK) return null
        return result.productDetailsList?.firstOrNull()
    }

    private fun mapFlowOutcome(result: BillingResult, purchases: List<Purchase>?): FlowOutcome =
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val purchase = purchases?.firstOrNull()
                when {
                    purchase == null -> FlowOutcome.Error("Payment succeeded but no purchase was returned.")
                    purchase.purchaseState == Purchase.PurchaseState.PURCHASED ->
                        FlowOutcome.Purchased(purchase.purchaseToken)
                    purchase.purchaseState == Purchase.PurchaseState.PENDING ->
                        FlowOutcome.Pending
                    else -> FlowOutcome.Error("Payment is in an unexpected state.")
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
        data class Purchased(val token: String) : FlowOutcome()
        object Pending : FlowOutcome()
        object UserCancelled : FlowOutcome()
        object AlreadyOwned : FlowOutcome()
        data class Error(val message: String) : FlowOutcome()
    }
}

private fun Purchase.toSnapshot(): PurchaseSnapshot =
    PurchaseSnapshot(
        productIds = products,
        state = purchaseState,
        acknowledged = isAcknowledged,
        token = purchaseToken,
    )

private fun pickMonthlyOffer(details: ProductDetails): ProductDetails.SubscriptionOfferDetails? {
    val offers = details.subscriptionOfferDetails.orEmpty()
        .filter { it.basePlanId == PremiumStore.BASE_PLAN_ID }
    if (offers.isEmpty()) return null
    return offers.firstOrNull { it.offerId == null }
}
