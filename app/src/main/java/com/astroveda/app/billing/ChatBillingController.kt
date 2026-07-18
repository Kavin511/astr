package com.astroveda.app.billing

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.astroveda.app.data.Persona
import com.astroveda.app.data.Wallet

/**
 * Per-session metering and billing brain for a paid chat consultation.
 *
 * Instantiate one [ChatBillingController] per chat session and call [onTick]
 * exactly once per second while the chat is active (e.g. inside a
 * `LaunchedEffect` that drives a `while(true) { delay(1_000); onTick() }` loop).
 * Destroy the controller when the user leaves the chat screen.
 *
 * ### Billing model
 * 1. Each persona has a per-lifetime free-minute allowance stored in [Wallet].
 *    Free seconds are consumed first.
 * 2. After the free allowance is exhausted, billing switches to per-minute:
 *    one full minute's cost (`pricePerMin * 100` paise) is debited from the
 *    wallet at the start of each new paid minute (i.e. at second 0, 60, 120 …
 *    of paid time). **Rounding rule: whole completed minutes only** — a partial
 *    minute at session end is NOT billed (the debit already happened at the
 *    start of that minute).
 * 3. If a debit fails (insufficient balance), [isPaywalled] is set to `true`
 *    and [canSend] returns `false`, blocking further messages.
 *
 * ### Thread safety
 * [onTick] must be called from the main thread (it writes Compose state). The
 * controller is not thread-safe by design — confine it to the composition.
 *
 * IMPORTANT — SECURITY NOTE:
 * Client-side metering is NOT secure for real money. A user could kill the app,
 * manipulate state, or replay ticks. In production, every message send must be
 * authorised by a server call that deducts balance atomically. See [Wallet] KDoc
 * for the full migration guide.
 *
 * @param persona The astrologer persona this session is with; provides
 *   [Persona.freeMinutes] and [Persona.pricePerMin].
 */
class ChatBillingController(private val persona: Persona) {

    // Total free seconds this persona grants (once per lifetime across all sessions).
    private val totalFreeSeconds: Int = persona.freeMinutes * 60

    // How many free seconds were already used in previous sessions with this persona.
    private val priorFreeSecondsUsed: Int = Wallet.freeSecondsUsed(persona.id)

    // Free seconds remaining at the START of this session.
    private val freeSecondsAtSessionStart: Int =
        (totalFreeSeconds - priorFreeSecondsUsed).coerceAtLeast(0)

    // --- Observable state ----------------------------------------------------

    /** Total wall-clock seconds elapsed since the session started. */
    var elapsedSeconds by mutableIntStateOf(0)
        private set

    /**
     * Free seconds still remaining in this session (counts down from
     * [freeSecondsAtSessionStart] to 0). Does not account for seconds from
     * other concurrent sessions — see the server-side migration note.
     */
    var freeSecondsLeft by mutableIntStateOf(freeSecondsAtSessionStart)
        private set

    /**
     * Rupee-equivalent cost accrued so far in this session (in paise).
     * Counts only paid minutes; free time costs 0.
     */
    var costPaiseSoFar by mutableIntStateOf(0)
        private set

    /**
     * True when the free allowance is exhausted AND the wallet cannot cover the
     * next paid minute. When true, [canSend] returns false and the UI should
     * show [com.astroveda.app.ui.wallet.Paywall].
     */
    var isPaywalled by mutableStateOf(false)
        private set

    // --- Internal counters ---------------------------------------------------

    // Seconds elapsed in the paid portion of this session (after free time ends).
    private var paidSeconds = 0

    // How many complete paid minutes have been billed so far in this session.
    private var minutesBilledSoFar = 0

    // --- Public API ----------------------------------------------------------

    /**
     * Returns `false` when [isPaywalled] is true (the send button should be
     * disabled and [com.astroveda.app.ui.wallet.Paywall] should be visible).
     */
    fun canSend(): Boolean = !isPaywalled

    /**
     * Advance the session clock by one second. Call exactly once per second
     * from a coroutine while the chat screen is active.
     *
     * Side effects (in order):
     * 1. Increments [elapsedSeconds].
     * 2. If free seconds remain, consumes one free second from [Wallet] and
     *    decrements [freeSecondsLeft].
     * 3. Once free seconds are exhausted, increments [paidSeconds]. At the
     *    start of each new paid minute (paidSeconds == 1, 61, 121, …) debits
     *    one minute's cost from [Wallet]. If the debit fails, sets [isPaywalled].
     */
    fun onTick() {
        if (isPaywalled) return // session frozen; stop counting

        elapsedSeconds++

        if (freeSecondsLeft > 0) {
            // Still within the free window — consume one free second.
            freeSecondsLeft--
            Wallet.addFreeSeconds(persona.id, 1)
            return
        }

        // Paid zone.
        paidSeconds++

        // Bill at the START of each new paid minute (whole-minute billing).
        // paidSeconds == 1 → entering minute 1
        // paidSeconds == 61 → entering minute 2, etc.
        val minuteEntering = ((paidSeconds - 1) / 60) + 1
        if (minuteEntering > minutesBilledSoFar) {
            val costPaise = persona.pricePerMin * 100
            val debited = Wallet.debit(costPaise)
            if (debited) {
                minutesBilledSoFar = minuteEntering
                costPaiseSoFar += costPaise
            } else {
                // Insufficient balance — freeze the session.
                isPaywalled = true
            }
        }
    }
}
