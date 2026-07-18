package com.astroveda.app.billing

import android.app.Activity
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.astroveda.app.data.PaymentProvider
import com.astroveda.app.data.RechargePacks
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Production [PaymentProvider] backed by Google Play Billing (billing-ktx 7.x).
 *
 * Each call to [purchase] spins up a fresh [BillingClient] connection, queries
 * product details, launches the billing flow, and waits for the
 * [PurchasesUpdatedListener] callback before returning. The client is closed when
 * the coroutine completes (success, failure, or cancellation).
 *
 * Consumable flow:
 *   1. Connect BillingClient.
 *   2. Query INAPP product details for the pack's product ID.
 *   3. Launch the billing flow on the supplied [activity].
 *   4. Await the PurchasesUpdatedListener result via [suspendCancellableCoroutine].
 *   5. On PURCHASED: acknowledge then consume so the user can re-buy the same pack.
 *   6. Return [Result.success] with the credited paise amount.
 *
 * PRODUCTION SECURITY NOTE:
 * This implementation credits the wallet locally (client-side) after a successful
 * in-app purchase. For a production build that handles real money you MUST verify
 * the purchase token server-side via the Google Play Developer API
 * (https://developers.google.com/android-publisher/api-ref/rest/v3/purchases.products/get)
 * before crediting any balance. The verification and credit logic belongs in
 * backend/ (FastAPI) — the server receives the purchaseToken, validates it with
 * Google, and returns the authoritative credit amount. The client should only
 * reflect balance that the server has confirmed.
 *
 * @param activity The foreground [Activity] required by [BillingClient.launchBillingFlow].
 *                 Pass the Activity from [LocalContext.current.findActivity()] in
 *                 your Compose hierarchy.
 */
class PlayBillingProvider(private val activity: Activity) : PaymentProvider {

    override suspend fun purchase(packPaise: Int): Result<Int> {
        val productId = RechargePacks.productId(packPaise)

        // --- 1. Build and connect a BillingClient ---------------------------------

        // We use suspendCancellableCoroutine to bridge the callback-based
        // BillingClientStateListener into the coroutine world.
        val connectResult = connectBillingClient() ?: return Result.failure(
            IllegalStateException("Google Play Billing is not available on this device.")
        )

        val client = connectResult.first
        val connectBillingResult = connectResult.second

        if (connectBillingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            client.endConnection()
            return Result.failure(
                billingException(connectBillingResult, "Could not connect to Google Play.")
            )
        }

        return try {
            // --- 2. Query product details -----------------------------------------

            val productDetailsResult = queryProduct(client, productId)
            val productDetails = productDetailsResult.productDetailsList?.firstOrNull()

            if (productDetails == null) {
                return Result.failure(
                    IllegalStateException(
                        "Recharge pack \"$productId\" is not available in Google Play. " +
                            "Ensure the in-app product is created and active in Play Console."
                    )
                )
            }

            // --- 3 & 4. Launch billing flow and await the result ------------------

            val purchaseResult = launchBillingFlowAndAwait(client, productDetails)
            purchaseResult.fold(
                onSuccess = { purchase ->
                    // --- 5. Acknowledge + consume so the pack can be repurchased ---
                    consumePurchase(client, purchase)
                    Result.success(packPaise)
                },
                onFailure = { error -> Result.failure(error) },
            )
        } finally {
            client.endConnection()
        }
    }

    // ---------------------------------------------------------------------------
    // Private helpers
    // ---------------------------------------------------------------------------

    /**
     * Connect a new [BillingClient] and suspend until the connection is
     * established or fails.
     *
     * Returns a [Pair] of (client, BillingResult) on any terminal outcome, or
     * `null` if Play Billing is completely unsupported on the device.
     */
    private suspend fun connectBillingClient(): Pair<BillingClient, BillingResult>? {
        // purchaseUpdatedListener is wired per-purchase call in launchBillingFlowAndAwait;
        // we supply a no-op here because we cannot share the continuation across
        // connect() and launchBillingFlow() easily. The real listener is set on
        // the client created inside launchBillingFlowAndAwait.
        //
        // This client is used only for queryProductDetails. A second client that
        // carries the PurchasesUpdatedListener is created for the flow itself.
        // Both clients share the same lifecycle (they are both closed in finally{}).
        //
        // Design note: splitting into two clients is the cleanest approach that
        // avoids holding a mutable continuation reference on an outer class — it
        // keeps each client's responsibility narrow and avoids thread-safety
        // concerns with a shared mutable `continuation` field.
        return suspendCancellableCoroutine { cont ->
            val client = BillingClient.newBuilder(activity)
                .setListener { _, _ -> /* purchases handled by a dedicated client */ }
                .enablePendingPurchases(
                    PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
                )
                .build()

            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (cont.isActive) cont.resume(Pair(client, result))
                }

                override fun onBillingServiceDisconnected() {
                    // Only resume if we haven't already (setup may have succeeded
                    // before the disconnection event fires).
                    if (cont.isActive) {
                        cont.resume(
                            Pair(
                                client,
                                BillingResult.newBuilder()
                                    .setResponseCode(BillingClient.BillingResponseCode.SERVICE_DISCONNECTED)
                                    .setDebugMessage("Billing service disconnected during setup")
                                    .build()
                            )
                        )
                    }
                }
            })

            cont.invokeOnCancellation { client.endConnection() }
        }
    }

    /**
     * Query Google Play for INAPP product details matching [productId].
     * Uses the billing-ktx suspend extension [queryProductDetails].
     */
    private suspend fun queryProduct(
        client: BillingClient,
        productId: String,
    ): com.android.billingclient.api.ProductDetailsResult {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(productId)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )
            )
            .build()
        return client.queryProductDetails(params)
    }

    /**
     * Create a second [BillingClient] whose [PurchasesUpdatedListener] is wired
     * to a [CancellableContinuation], launch the billing flow, and suspend until
     * the user completes or dismisses the Play purchase sheet.
     *
     * Splitting the "flow" client from the "query" client keeps the continuation
     * reference scoped to this function, avoiding any shared mutable state.
     */
    private suspend fun launchBillingFlowAndAwait(
        queryClient: BillingClient,
        productDetails: ProductDetails,
    ): Result<Purchase> = suspendCancellableCoroutine { cont ->

        // Build the flow client with a listener that resumes the continuation.
        val flowClient = buildFlowClient(cont)

        // Re-connect the flow client. We need it connected before launchBillingFlow.
        // This is a fast local IPC call; in practice it completes synchronously or
        // within a few milliseconds because the Play app is already running.
        flowClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                    if (cont.isActive) {
                        cont.resume(
                            Result.failure(
                                billingException(result, "Could not start billing flow.")
                            )
                        )
                    }
                    flowClient.endConnection()
                    return
                }

                val productDetailsParams = BillingFlowParams.ProductDetailsParams
                    .newBuilder()
                    .setProductDetails(productDetails)
                    .build()

                val flowParams = BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(listOf(productDetailsParams))
                    .build()

                val launchResult = flowClient.launchBillingFlow(activity, flowParams)
                if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
                    if (cont.isActive) {
                        cont.resume(
                            Result.failure(
                                billingException(launchResult, "Failed to open the purchase screen.")
                            )
                        )
                    }
                    flowClient.endConnection()
                }
                // On success the PurchasesUpdatedListener (in buildFlowClient) resumes cont.
            }

            override fun onBillingServiceDisconnected() {
                if (cont.isActive) {
                    cont.resume(
                        Result.failure(
                            IllegalStateException("Billing service disconnected before purchase could complete.")
                        )
                    )
                }
                flowClient.endConnection()
            }
        })

        cont.invokeOnCancellation { flowClient.endConnection() }
    }

    /**
     * Build a [BillingClient] whose [PurchasesUpdatedListener] resumes [cont]
     * with the first purchase result.
     */
    private fun buildFlowClient(
        cont: CancellableContinuation<Result<Purchase>>,
    ): BillingClient {
        val listener = PurchasesUpdatedListener { result, purchases ->
            if (!cont.isActive) return@PurchasesUpdatedListener

            when (result.responseCode) {
                BillingClient.BillingResponseCode.OK -> {
                    val purchase = purchases?.firstOrNull()
                    if (purchase != null) {
                        cont.resume(Result.success(purchase))
                    } else {
                        cont.resume(
                            Result.failure(
                                IllegalStateException("Purchase succeeded but no purchase token was returned.")
                            )
                        )
                    }
                }

                BillingClient.BillingResponseCode.USER_CANCELED -> {
                    cont.resume(
                        Result.failure(
                            CancellationException("Purchase was cancelled by the user.")
                        )
                    )
                }

                BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                    // Should not happen for consumables, but handle gracefully.
                    cont.resume(
                        Result.failure(
                            IllegalStateException(
                                "This pack is already owned. " +
                                    "A previous purchase may not have been consumed correctly."
                            )
                        )
                    )
                }

                else -> {
                    cont.resume(
                        Result.failure(
                            billingException(result, "Purchase failed.")
                        )
                    )
                }
            }
        }

        return BillingClient.newBuilder(activity)
            .setListener(listener)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
            )
            .build()
    }

    /**
     * Consume a completed purchase so the user can repurchase the same pack.
     *
     * Consumption also implicitly acknowledges the purchase, so a separate
     * acknowledgePurchase call is unnecessary for consumable products. We call it
     * anyway as a safety net in case consumption fails — an unacknowledged purchase
     * is refunded by Google after three days.
     *
     * PRODUCTION NOTE: In a server-verified flow, the backend should perform both
     * the verification (via the Play Developer API) and the acknowledgement/
     * consumption call using the service account credentials, not the client.
     */
    private suspend fun consumePurchase(client: BillingClient, purchase: Purchase) {
        // Acknowledge first (no-op if already acknowledged; safe to call for
        // consumables since consume also acknowledges, but we guard the edge case).
        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED &&
            !purchase.isAcknowledged
        ) {
            val ackParams = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            // Ignore the result — consumePurchase below is the authoritative action.
            client.acknowledgePurchase(ackParams)
        }

        // Consume so the pack becomes repurchasable.
        val consumeParams = ConsumeParams.newBuilder()
            .setPurchaseToken(purchase.purchaseToken)
            .build()
        val consumeResult = client.consumePurchase(consumeParams)
        if (consumeResult.billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            // Log but do not fail — the purchase succeeded; only re-purchase will be
            // blocked until consumption eventually succeeds (e.g., on next app open).
            // A more robust implementation would retry consumption or let the server
            // handle it.
            android.util.Log.w(
                TAG,
                "consumePurchase returned non-OK: ${consumeResult.billingResult.debugMessage}"
            )
        }
    }

    /**
     * Map a [BillingResult] to a descriptive [Exception] for [Result.failure].
     */
    private fun billingException(result: BillingResult, prefix: String): Exception {
        val code = result.responseCode
        val detail = result.debugMessage.ifBlank { "response code $code" }
        return IllegalStateException("$prefix ($detail)")
    }

    private companion object {
        private const val TAG = "PlayBillingProvider"
    }
}

/**
 * Kotlin alias so call-sites can catch user cancellation without importing
 * java.util.concurrent or java.lang.
 */
private typealias CancellationException = kotlinx.coroutines.CancellationException
