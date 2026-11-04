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

    const val PRIVACY_POLICY_URL = "https://pushya-astrology.web.app/privacy.html"

    // Google Play requires a web-based account-deletion option for apps that support sign-in.
    const val ACCOUNT_DELETION_URL = "https://pushya-astrology.web.app/delete-account.html"

    const val SUPPORT_EMAIL = "kavinalmighty@gmail.com"
}
