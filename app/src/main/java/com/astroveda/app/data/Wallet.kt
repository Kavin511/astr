package com.astroveda.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * App-wide, Compose-observable wallet that tracks the user's prepaid balance and
 * per-persona free-minute consumption.
 *
 * Balance is stored in PAISE (1 rupee = 100 paise) as an [Int] to avoid
 * floating-point rounding errors in monetary arithmetic.
 *
 * Call [init] once at app startup (exactly like [AstroSettings.init]).
 *
 * IMPORTANT — SECURITY NOTE:
 * This is a client-side wallet implementation intended for UI prototyping only.
 * Client-side balance and metering are NOT secure for real money: a determined
 * user can manipulate shared preferences or memory. Before shipping to production
 * you MUST move balance storage, metering, and payment verification entirely to
 * the backend/ FastAPI service:
 *   - Balance lives in the server database, never on-device.
 *   - Each chat tick is authorised by a server call that atomically checks and
 *     debits the balance.
 *   - Payment webhooks (Razorpay / Google Play Billing) credit the balance
 *     server-side; the client only reads a server-provided balance.
 */
object Wallet {

    private const val PREFS = "wallet"
    private const val KEY_BALANCE_PAISE = "balance_paise"
    private const val KEY_FREE_SECONDS_PREFIX = "free_secs_"

    private var prefs: SharedPreferences? = null

    // --- Observable balance --------------------------------------------------

    private var _balancePaise by mutableStateOf(0)

    /** Current balance in paise. Compose-observable — reads trigger recomposition. */
    val balancePaise: Int
        get() = _balancePaise

    // --- Lifecycle -----------------------------------------------------------

    /**
     * Load persisted wallet data. Call once from [com.astroveda.app.AstrApp.onCreate]
     * (or your Application subclass) before any UI is composed, exactly as
     * [AstroSettings.init] is called.
     */
    fun init(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        _balancePaise = p.getInt(KEY_BALANCE_PAISE, 0)
    }

    // --- Balance operations --------------------------------------------------

    /** Balance expressed in rupees for display purposes (two decimal places). */
    fun balanceRupees(): Double = _balancePaise / 100.0

    /** Returns true if the wallet holds at least [paise] paise. */
    fun canAfford(paise: Int): Boolean = _balancePaise >= paise

    /**
     * Add [paise] to the balance (e.g. after a successful recharge).
     * Persists immediately.
     */
    fun credit(paise: Int) {
        require(paise > 0) { "Credit amount must be positive" }
        _balancePaise += paise
        persist()
    }

    /**
     * Subtract [paise] from the balance.
     *
     * Returns `true` if the debit succeeded; `false` if the balance was
     * insufficient (balance is NOT modified in the false case).
     */
    fun debit(paise: Int): Boolean {
        require(paise > 0) { "Debit amount must be positive" }
        if (_balancePaise < paise) return false
        _balancePaise -= paise
        persist()
        return true
    }

    private fun persist() {
        prefs?.edit()?.putInt(KEY_BALANCE_PAISE, _balancePaise)?.apply()
    }

    /**
     * Reset the wallet to a pristine state: zero balance and cleared free-minute
     * ledger for every persona. Used by account deletion (Google Play policy
     * requires that in-app deletion also wipes locally-stored user data).
     *
     * Persists immediately so the reset survives process death.
     */
    fun reset() {
        _balancePaise = 0
        // Clear every key in the wallet prefs — balance and every
        // KEY_FREE_SECONDS_PREFIX + personaId entry in one commit.
        prefs?.edit()?.clear()?.apply()
    }

    // --- Free-minute tracking ------------------------------------------------

    /**
     * Returns the number of free seconds already consumed in sessions with
     * [personaId]. Free minutes are tracked per-persona and never reset
     * (once-per-persona lifetime entitlement).
     */
    fun freeSecondsUsed(personaId: String): Int =
        prefs?.getInt(KEY_FREE_SECONDS_PREFIX + personaId, 0) ?: 0

    /**
     * Record that [secs] additional free seconds were consumed in a session
     * with [personaId]. Persists immediately.
     */
    fun addFreeSeconds(personaId: String, secs: Int) {
        require(secs > 0) { "Added seconds must be positive" }
        val current = freeSecondsUsed(personaId)
        prefs?.edit()
            ?.putInt(KEY_FREE_SECONDS_PREFIX + personaId, current + secs)
            ?.apply()
    }
}
