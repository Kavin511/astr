package com.astroveda.app

import android.app.Application
import android.content.pm.ApplicationInfo
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.AuthManager
import com.astroveda.app.data.Cities
import com.astroveda.app.data.ConsentStore
import com.astroveda.app.data.ProfileStore
import com.astroveda.app.data.Wallet
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.playintegrity.PlayIntegrityAppCheckProviderFactory

class AstrApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ProfileStore.init(this)  // restore the saved kundli on launch
        Cities.init(this)        // decompress + open the bundled India atlas
        AstroSettings.init(this) // restore ayanamsa / chart-style preferences
        ConsentStore.init(this)  // restore privacy-consent flag
        Wallet.init(this)        // restore wallet balance + free-minute usage
        AuthManager.init()       // attach the Firebase auth-state listener
        installAppCheck()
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
            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                if (debuggable) DebugAppCheckProviderFactory.getInstance()
                else PlayIntegrityAppCheckProviderFactory.getInstance(),
            )
        }
    }
}
