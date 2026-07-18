package com.astroveda.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/**
 * Remote data source for the AstroVeda server-authoritative wallet.
 *
 * This class talks to the FastAPI backend (`backend/app/wallet.py`) over HTTP.
 * All balance amounts are in **paise** (integers); 1 rupee = 100 paise.
 *
 * ## Why this exists
 *
 * [Wallet] stores the balance in SharedPreferences — convenient for the
 * prototype, but unsafe for real money because a determined user can write an
 * arbitrary value on a rooted device. [WalletApi] is the replacement: the
 * server holds the single source of truth, and every credit or debit goes
 * through a verified HTTP round-trip.
 *
 * ## How to make the app server-authoritative
 *
 * **`ChatBillingController`**
 * Replace every `Wallet.debit(paise)` call with:
 * ```kotlin
 * val result = walletApi.debit(uid, paise, "chat:$personaId:tick")
 * if (result.isFailure) { /* handle insufficient balance or network error */ }
 * ```
 * Use the returned `balance_paise` to update the UI.
 *
 * **Recharge / purchase flow**
 * After `BillingClient` delivers a `Purchase`, call:
 * ```kotlin
 * val result = walletApi.verifyPurchase(uid, purchase.products[0], purchase.purchaseToken, packPaise)
 * // result.getOrNull() is the new balance in paise
 * ```
 * Do NOT call `Wallet.credit` — the server credits on successful verification.
 *
 * **Balance display**
 * Call `walletApi.getBalance(uid)` on app resume (or after any transaction) and
 * display the returned value. `Wallet.balancePaise` (SharedPreferences) can be
 * used as a transient display cache but must always be refreshed from the server.
 *
 * **`Wallet.kt`**
 * Can be kept temporarily as a UI cache during migration.
 * `Wallet.addFreeSeconds` / `Wallet.freeSecondsUsed` can remain client-side
 * (they gate UX, not billing).
 *
 * ## Usage
 * ```kotlin
 * private val walletApi = WalletApi(ChatConfig.baseUrl)
 *
 * // Inside a coroutine / ViewModel:
 * val balance: Int = walletApi.getBalance(uid).getOrThrow()
 * ```
 *
 * @param baseUrl Base URL of the FastAPI backend, e.g. `http://localhost:8000`.
 *   Uses [ChatConfig.baseUrl] by default so it shares the same config as [ChatClient].
 * @param client OkHttp client. Defaults to a plain instance; callers can inject
 *   a shared client with auth interceptors as needed.
 */
class WalletApi(
    private val baseUrl: String = ChatConfig.baseUrl,
    private val client: OkHttpClient = OkHttpClient(),
) {

    // -------------------------------------------------------------------------
    // Private helpers
    // -------------------------------------------------------------------------

    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    /**
     * Execute a synchronous OkHttp call on [Dispatchers.IO] and decode the
     * JSON body to [T]. Returns [Result.failure] on network errors or
     * non-2xx responses.
     */
    private suspend inline fun <reified T> get(path: String): Result<T> =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder()
                    .url("$baseUrl$path")
                    .get()
                    .build()
                client.newCall(request).execute().use { response ->
                    val body = response.body?.string()
                        ?: throw IOException("Empty response body from $path")
                    if (!response.isSuccessful) {
                        throw WalletApiException(response.code, body)
                    }
                    json.decodeFromString<T>(body)
                }
            }
        }

    private suspend inline fun <reified B, reified T> post(path: String, body: B): Result<T> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encoded = json.encodeToString(body)
                val requestBody = encoded.toRequestBody(jsonMediaType)
                val request = Request.Builder()
                    .url("$baseUrl$path")
                    .post(requestBody)
                    .build()
                client.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string()
                        ?: throw IOException("Empty response body from $path")
                    if (!response.isSuccessful) {
                        throw WalletApiException(response.code, responseBody)
                    }
                    json.decodeFromString<T>(responseBody)
                }
            }
        }

    // -------------------------------------------------------------------------
    // Public API
    // -------------------------------------------------------------------------

    /**
     * Fetch the user's server-authoritative balance.
     *
     * @param uid Firebase UID of the user.
     * @return [Result] wrapping the balance in paise on success, or a
     *   [WalletApiException] / [IOException] on failure.
     */
    suspend fun getBalance(uid: String): Result<Int> =
        get<BalanceDto>("/wallet/$uid").map { it.balancePaise }

    /**
     * Verify a Google Play purchase and credit the wallet.
     *
     * The server calls the Google Play Developer API; the balance is only
     * credited when the purchase token is valid. Duplicate tokens are
     * silently de-duplicated (idempotent).
     *
     * @param uid Firebase UID.
     * @param productId Google Play SKU, e.g. `"coins_500"`.
     * @param purchaseToken Raw token from [com.android.billingclient.api.Purchase.purchaseToken].
     * @param packPaise Amount to credit in paise. The server verifies the token
     *   before crediting; never send a locally-inflated value.
     * @return [Result] wrapping the new balance in paise on success.
     *   [WalletApiException] with code 402 means the token was rejected.
     */
    suspend fun verifyPurchase(
        uid: String,
        productId: String,
        purchaseToken: String,
        packPaise: Int,
    ): Result<Int> = post<VerifyPurchaseRequest, VerifyPurchaseResponse>(
        path = "/wallet/$uid/verify-purchase",
        body = VerifyPurchaseRequest(
            productId = productId,
            purchaseToken = purchaseToken,
            packPaise = packPaise,
        ),
    ).map { it.balancePaise }

    /**
     * Atomically debit *paise* from the user's wallet.
     *
     * Call this from the chat metering loop instead of `Wallet.debit`. The
     * client must NOT pre-decrement a local counter; wait for a 200 before
     * treating the debit as committed.
     *
     * @param uid Firebase UID.
     * @param paise Amount to debit (must be > 0).
     * @param reason Human-readable reason recorded in the server ledger,
     *   e.g. `"chat:aarav:tick"`.
     * @return [Result] wrapping the new balance in paise on success.
     *   [WalletApiException] with code 402 means insufficient balance.
     */
    suspend fun debit(uid: String, paise: Int, reason: String): Result<Int> =
        post<DebitRequest, DebitResponse>(
            path = "/wallet/$uid/debit",
            body = DebitRequest(paise = paise, reason = reason),
        ).map { it.balancePaise }

    // -------------------------------------------------------------------------
    // DTOs
    // -------------------------------------------------------------------------

    @Serializable
    private data class BalanceDto(
        @SerialName("uid") val uid: String,
        @SerialName("balance_paise") val balancePaise: Int,
    )

    @Serializable
    private data class VerifyPurchaseRequest(
        @SerialName("product_id") val productId: String,
        @SerialName("purchase_token") val purchaseToken: String,
        @SerialName("pack_paise") val packPaise: Int,
    )

    @Serializable
    private data class VerifyPurchaseResponse(
        @SerialName("uid") val uid: String,
        @SerialName("credited_paise") val creditedPaise: Int,
        @SerialName("balance_paise") val balancePaise: Int,
        @SerialName("dev_mode") val devMode: Boolean = false,
    )

    @Serializable
    private data class DebitRequest(
        @SerialName("paise") val paise: Int,
        @SerialName("reason") val reason: String,
    )

    @Serializable
    private data class DebitResponse(
        @SerialName("uid") val uid: String,
        @SerialName("debited_paise") val debitedPaise: Int,
        @SerialName("balance_paise") val balancePaise: Int,
    )
}

/**
 * Thrown when the wallet backend returns a non-2xx HTTP status.
 *
 * @param httpCode The HTTP status code (e.g. 402 for insufficient balance).
 * @param body Raw response body for debugging.
 */
class WalletApiException(val httpCode: Int, val body: String) :
    IOException("Wallet API error $httpCode: $body")
