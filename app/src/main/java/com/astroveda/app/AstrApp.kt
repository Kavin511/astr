package com.astroveda.app

import android.app.Application
import android.content.pm.ApplicationInfo
import com.astroveda.app.data.Analytics
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.AuthManager
import com.astroveda.app.data.Cities
import com.astroveda.app.data.ConsentStore
import com.astroveda.app.data.FirebaseServices
import com.astroveda.app.data.PanchangSettings
import com.astroveda.app.data.PeopleStore
import com.astroveda.app.data.planner.PlannerStore
import com.astroveda.app.data.PremiumGating
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.data.ProfileStore
import com.astroveda.app.data.ReminderSettings
import com.astroveda.app.data.RevealStore
import com.astroveda.app.data.StreakStore
import com.astroveda.app.data.ask.AskAllowance
import com.astroveda.app.data.ask.AskStore
import com.astroveda.app.feedback.ReviewPrompt
import com.astroveda.app.notif.DailyReminder
import com.astroveda.app.wear.WatchSync
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.AppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

class AstrApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AstroSettings.init(this) // restore ayanamsa / chart-style preferences
        ProfileStore.init(this)  // restore the saved kundli on launch
        PeopleStore.init(this)   // restore the list of saved family / friends
        Cities.init(this)        // decompress + open the bundled India atlas
        ConsentStore.init(this)  // restore privacy-consent flag
        AskStore.init(this)
        AskAllowance.init(this)
        PremiumStore.init(this)  // restore cached isPremium; query Play in background
        StreakStore.init(this)   // restore the daily-reading streak
        ReminderSettings.init(this) // restore daily-reminder on/off + time
        RevealStore.init(this)      // restore whether the cosmic-profile reveal was shown
        PanchangSettings.init(this) // restore the Today Panchang city override
        PlannerStore.init(this)     // Life Planner goals
        Analytics.init(this)        // consent-gated funnel events
        ReviewPrompt.init(this)     // Play in-app review after a reading, when eligible
        AuthManager.init()       // attach the Firebase auth-state listener
        installAppCheck()
        // Analytics/Crashlytics/Remote Config/Firestore — collection gated on
        // consent, with a separate Settings opt-out. Remote Config fetch is
        // deferred until first-run consent so no network traffic goes out
        // before the user has agreed to the privacy terms.
        FirebaseServices.init(
            context = this,
            consentGranted = ConsentStore.hasConsented,
            analyticsEnabled = ConsentStore.analyticsEnabled,
        )
        ConsentStore.onConsentChanged = { analyticsOn ->
            FirebaseServices.applyConsent(analyticsOn)
            if (ConsentStore.hasConsented) FirebaseServices.ensureRemoteConfigStarted()
        }
        val applyPremiumGrant = {
            PremiumStore.setGranted(
                PremiumGating.isGranted(AuthManager.user?.uid, FirebaseServices.premiumGrantList())
            )
        }
        AuthManager.onUserChanged = applyPremiumGrant
        FirebaseServices.onConfigActivated = applyPremiumGrant
        applyPremiumGrant()
        DailyReminder.createChannel(this) // daily-horoscope reminder channel + job
        DailyReminder.renameChannelOnLanguageChange(this)
        DailyReminder.apply(this, keepExisting = true) // schedule/cancel per ReminderSettings
        WatchSync.start(this)
    }

    /**
     * Protects the Firebase AI Logic (Gemini) endpoint from abuse. No-op until
     * Firebase is configured (google-services.json present → FirebaseApp exists),
     * so the app runs fine before setup. Debug builds use the debug provider
     * (register the token printed in Logcat); release uses Play Integrity.
     */
    private fun installAppCheck() {
        runCatching {
            if (FirebaseApp.getApps(this).isEmpty()) return
            val debuggable = (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
            // The debug provider lives in a debugImplementation-only dependency,
            // so it's absent from release builds — load it reflectively to keep
            // the release variant compiling and lean.
            val factory: AppCheckProviderFactory = if (debuggable) {
                Class.forName("com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory")
                    .getMethod("getInstance")
                    .invoke(null) as AppCheckProviderFactory
            } else {
                PlayIntegrityAppCheckProviderFactory.getInstance()
            }
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(factory)
        }
    }
}
