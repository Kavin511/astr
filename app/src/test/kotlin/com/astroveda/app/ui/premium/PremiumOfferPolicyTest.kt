package com.astroveda.app.ui.premium

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PremiumOfferPolicyTest {

    private fun shouldShow(
        revealSeen: Boolean = true,
        notificationStepDone: Boolean = true,
        alreadyShown: Boolean = false,
        premiumActive: Boolean = false,
        plansKnown: Boolean = true,
    ) = PremiumOfferPolicy.shouldShow(revealSeen, notificationStepDone, alreadyShown, premiumActive, plansKnown)

    @Test
    fun theFirstRevealOnceTheNotificationStepIsDoneShowsTheOffer() {
        assertTrue(shouldShow())
    }

    @Test
    fun anOfferAlreadyShownIsNeverShownAgain() {
        assertFalse(shouldShow(alreadyShown = true))
    }

    @Test
    fun anActiveSubscriberNeverSeesTheOffer() {
        assertFalse(shouldShow(premiumActive = true))
    }

    @Test
    fun noOfferBeforeTheRevealHasBeenSeen() {
        assertFalse(shouldShow(revealSeen = false))
    }

    @Test
    fun noOfferBeforeTheNotificationStepIsDone() {
        assertFalse(shouldShow(notificationStepDone = false))
    }

    @Test
    fun noOfferWhilePlayPlansAreNotKnown() {
        assertFalse(shouldShow(plansKnown = false))
    }
}
