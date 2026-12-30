package com.astroveda.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import android.widget.RemoteViews
import com.astroveda.app.MainActivity
import com.astroveda.app.R
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.PanchangSettings
import com.astroveda.app.data.ProfileStore
import com.astroveda.app.ui.today.TimeFormat
import com.astroveda.app.ui.today.TodayText
import com.astroveda.app.ui.today.panchangWidgetContent
import com.astroveda.core.ChartConfig
import com.astroveda.core.PanchangEngine
import com.astroveda.core.Place
import com.astroveda.core.SwissEphemeris
import com.astroveda.core.phrasesFor
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

/** Home-screen widget with the Tithi and Nakshatra in force now, refreshed by the system's periodic update. */
class PanchangWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        val pending = goAsync()
        Thread {
            try {
                val views = build(context)
                appWidgetIds.forEach { manager.updateAppWidget(it, views) }
            } finally {
                pending.finish()
            }
        }.start()
    }

    private fun build(context: Context): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_panchang)
        val open = PendingIntent.getActivity(
            context, 0, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        views.setOnClickPendingIntent(R.id.widget_root, open)

        val t = TodayText.forLanguage(AstroSettings.language)
        views.setTextViewText(R.id.widget_title, t.panchangTitle)
        runBlocking { withTimeoutOrNull(5_000) { ProfileStore.restored.first { it } } }
        val city = PanchangSettings.city
        if (city == null) {
            views.setTextViewText(R.id.widget_tithi_label, "")
            views.setTextViewText(R.id.widget_tithi, t.widgetSetup)
            views.setTextViewText(R.id.widget_nakshatra_label, "")
            views.setTextViewText(R.id.widget_nakshatra, "")
            return views
        }

        runCatching {
            val lang = AstroSettings.language
            val zone = ZoneId.of(city.tz)
            val place = Place(city.lat, city.lon, city.tz)
            val eph = SwissEphemeris(ChartConfig())
            val now = Instant.now()
            var panchang = PanchangEngine.compute(eph, now.atZone(zone).toLocalDate(), place)
            if (now.isBefore(panchang.sunrise)) {
                panchang = PanchangEngine.compute(eph, panchang.date.minusDays(1), place)
            }
            val fmt = TimeFormat(Locale(lang.code, "IN"), zone, DateFormat.is24HourFormat(context), panchang.date)
            panchangWidgetContent(t, panchang, now, phrasesFor(lang.code), fmt)
        }.onSuccess {
            views.setTextViewText(R.id.widget_tithi_label, it.tithiLabel)
            views.setTextViewText(R.id.widget_tithi, it.tithi)
            views.setTextViewText(R.id.widget_nakshatra_label, it.nakshatraLabel)
            views.setTextViewText(R.id.widget_nakshatra, it.nakshatra)
        }.onFailure {
            views.setTextViewText(R.id.widget_tithi_label, "")
            views.setTextViewText(R.id.widget_tithi, t.loadError)
            views.setTextViewText(R.id.widget_nakshatra_label, "")
            views.setTextViewText(R.id.widget_nakshatra, "")
        }
        return views
    }
}
