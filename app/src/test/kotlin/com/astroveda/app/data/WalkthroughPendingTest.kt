package com.astroveda.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WalkthroughPendingTest {

    @Test
    fun choosingALanguageQueuesTheWalkthroughUntilSeen() {
        AstroSettings.markLanguageChosen()
        assertTrue(AstroSettings.walkthroughPending)

        AstroSettings.markWalkthroughSeen()
        assertFalse(AstroSettings.walkthroughPending)
    }
}
