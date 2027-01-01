package com.astroveda.app.ui.premium

/** Decides whether the one-time Premium offer follows the first cosmic-profile reveal. */
object PremiumOfferPolicy {

    fun shouldShow(
        revealSeen: Boolean,
        notificationStepDone: Boolean,
        alreadyShown: Boolean,
        premiumActive: Boolean,
        plansKnown: Boolean,
    ): Boolean = revealSeen && notificationStepDone && !alreadyShown && !premiumActive && plansKnown
}
