package com.astroveda.app.data

/**
 * Build-time feature flags for staged rollout.
 *
 * [CHAT_ENABLED] gates live astrologer chat. It stays **off** for the free v1
 * because live chat depends on external setup that isn't a code concern:
 *   - Firebase App Check registration (else App Check blocks the AI endpoint),
 *   - Firebase billing / AI Logic enabled (per-message Gemini cost), and
 *   - a server-authoritative wallet before charging real money.
 * Flip to `true` once those are in place; the chat UI and wallet paths are all
 * built and ready behind this flag.
 */
object Features {
    const val CHAT_ENABLED = false
}
