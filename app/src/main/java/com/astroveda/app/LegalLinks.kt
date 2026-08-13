package com.astroveda.app

/**
 * Single source of truth for all externally hosted legal URLs.
 *
 * ╔══════════════════════════════════════════════════════════════════════╗
 * ║  BEFORE PLAY SUBMISSION — change exactly these two values:          ║
 * ║    PRIVACY_POLICY_URL    → the hosted privacy-policy page URL       ║
 * ║    ACCOUNT_DELETION_URL  → the hosted account-deletion request URL  ║
 * ║  No other file needs touching; every screen already reads from here.║
 * ╚══════════════════════════════════════════════════════════════════════╝
 */
object LegalLinks {

    // TODO: set once hosted — replace with the real privacy-policy URL before Play submission.
    const val PRIVACY_POLICY_URL = "https://REPLACE-ME.example.com/privacy"

    // TODO: set once hosted — replace with the real account-deletion URL before Play submission.
    // Google Play requires a web-based account-deletion option for apps that support sign-in.
    const val ACCOUNT_DELETION_URL = "https://REPLACE-ME.example.com/delete-account"
}
