package com.astroveda.app.feedback

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import com.astroveda.app.BuildConfig
import com.astroveda.app.LegalLinks
import com.astroveda.app.data.Analytics
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.PremiumStore
import com.astroveda.app.ui.profile.ProfileText

/** Help & feedback email and the Play Store listing, opened from Profile. */
object Feedback {

    /** What the feedback email reports about the install: never the account or birth data. */
    data class Diagnostics(
        val versionName: String,
        val versionCode: Int,
        val manufacturer: String,
        val model: String,
        val androidRelease: String,
        val sdkInt: Int,
        val languageCode: String,
        val premium: Boolean,
    )

    fun subject(template: String, versionName: String): String = template.replace("{version}", versionName)

    fun body(footer: String, d: Diagnostics): String = buildString {
        append("\n\n\n—\n")
        append(footer).append('\n')
        append("App: ${d.versionName} (${d.versionCode})\n")
        append("Device: ${d.manufacturer} ${d.model}\n")
        append("Android: ${d.androidRelease} (API ${d.sdkInt})\n")
        append("Language: ${d.languageCode}\n")
        append("Premium: ${if (d.premium) "yes" else "no"}")
    }

    fun openEmail(context: Context) {
        Analytics.log(Analytics.Event.FEEDBACK_OPEN)
        val t = ProfileText.forLanguage(AstroSettings.language)
        val subject = subject(t.feedbackSubject, BuildConfig.VERSION_NAME)
        val body = body(t.feedbackFooter, diagnostics())
        val intent = Intent(Intent.ACTION_SENDTO, Uri.fromParts("mailto", LegalLinks.SUPPORT_EMAIL, null))
            .putExtra(Intent.EXTRA_EMAIL, arrayOf(LegalLinks.SUPPORT_EMAIL))
            .putExtra(Intent.EXTRA_SUBJECT, subject)
            .putExtra(Intent.EXTRA_TEXT, body)
        try {
            context.startActivity(intent)
        } catch (_: ActivityNotFoundException) {
            val clipboard = context.getSystemService(ClipboardManager::class.java)
            clipboard?.setPrimaryClip(
                ClipData.newPlainText(LegalLinks.SUPPORT_EMAIL, "${LegalLinks.SUPPORT_EMAIL}\n$subject\n$body"),
            )
            Toast.makeText(context, t.noEmailApp, Toast.LENGTH_LONG).show()
        }
    }

    fun openStoreListing(context: Context) {
        val id = context.packageName
        val market = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$id"))
        val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$id"))
        try {
            context.startActivity(market)
        } catch (_: ActivityNotFoundException) {
            try {
                context.startActivity(web)
            } catch (_: ActivityNotFoundException) {
                val t = ProfileText.forLanguage(AstroSettings.language)
                Toast.makeText(context, t.storeUnavailable, Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun diagnostics() = Diagnostics(
        versionName = BuildConfig.VERSION_NAME,
        versionCode = BuildConfig.VERSION_CODE,
        manufacturer = Build.MANUFACTURER,
        model = Build.MODEL,
        androidRelease = Build.VERSION.RELEASE,
        sdkInt = Build.VERSION.SDK_INT,
        languageCode = AstroSettings.language.code,
        premium = PremiumStore.isPremium.value,
    )
}
