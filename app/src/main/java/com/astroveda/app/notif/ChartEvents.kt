package com.astroveda.app.notif

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.astroveda.app.MainActivity
import com.astroveda.app.R
import com.astroveda.app.data.AstroSettings
import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.data.PanchangSettings
import com.astroveda.app.data.ProfileStore
import com.astroveda.app.data.ReminderSettings
import com.astroveda.app.data.UserProfile
import com.astroveda.app.data.planner.PlannerStore
import com.astroveda.app.ui.l10n.Localized
import com.astroveda.app.ui.planner.PlannerRepository
import com.astroveda.app.ui.planner.PlannerText
import com.astroveda.core.Body
import com.astroveda.core.GoalKind
import com.astroveda.core.Place
import com.astroveda.core.StationKind
import com.astroveda.core.SwissEphemeris
import com.astroveda.core.Tier
import com.astroveda.core.TimeWindow
import com.astroveda.core.TransitSearch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/** One upcoming event worth a weekly heads-up. */
internal sealed interface ChartEvent {
    val date: LocalDate

    data class GoalWindow(val goal: String, override val date: LocalDate) : ChartEvent
    data class MercuryRetrograde(override val date: LocalDate) : ChartEvent
}

/**
 * The event to announce from [today]: the soonest goal window opening within
 * [ChartEvents.LOOKAHEAD_DAYS], else a Mercury retrograde station in that span.
 * Pure: unit-testable.
 */
internal fun pickEvent(today: LocalDate, goalWindows: List<ChartEvent.GoalWindow>, mercuryRetro: LocalDate?): ChartEvent? {
    val horizon = today.plusDays(ChartEvents.LOOKAHEAD_DAYS)
    fun soon(d: LocalDate) = d.isAfter(today) && !d.isAfter(horizon)
    return goalWindows.filter { soon(it.date) }.minByOrNull { it.date }
        ?: mercuryRetro?.takeIf(::soon)?.let { ChartEvent.MercuryRetrograde(it) }
}

/**
 * Weekly timing alerts, a job separate from the daily reminder. It runs only
 * while reminders are on, four hours after the reminder time so the two never
 * land together, and posts at most once in [MIN_GAP_DAYS].
 */
object ChartEvents {
    const val CHANNEL_ID = "timing_alerts"
    const val LOOKAHEAD_DAYS = 7L
    private const val MIN_GAP_DAYS = 6L
    private const val OFFSET_HOURS = 4
    private const val NOTIFICATION_ID = 1002
    private const val WORK_NAME = "chart_events_weekly"
    private const val PREFS = "chart_events"
    private const val KEY_LAST = "last_posted_epoch_day"

    fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val s = ChartEventText.forLanguage(AstroSettings.language)
        val channel = NotificationChannel(CHANNEL_ID, s.channelName, NotificationManager.IMPORTANCE_DEFAULT)
            .apply { description = s.channelDescription }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    fun apply(context: Context, keepExisting: Boolean = false) {
        val wm = WorkManager.getInstance(context)
        if (!ReminderSettings.enabled) {
            wm.cancelUniqueWork(WORK_NAME)
            return
        }
        createChannel(context)
        val delay = nextReminderDelayMillis(
            LocalDateTime.now(ZoneId.systemDefault()),
            (ReminderSettings.hour + OFFSET_HOURS) % 24, ReminderSettings.minute,
        )
        val request = PeriodicWorkRequestBuilder<ChartEventsWorker>(7, TimeUnit.DAYS)
            .setInitialDelay(delay, TimeUnit.MILLISECONDS)
            .build()
        val policy = if (keepExisting) {
            ExistingPeriodicWorkPolicy.KEEP
        } else {
            ExistingPeriodicWorkPolicy.CANCEL_AND_REENQUEUE
        }
        wm.enqueueUniquePeriodicWork(WORK_NAME, policy, request)
    }

    /** Post the week's alert if one is due. Public so verification can trigger it on demand. */
    suspend fun postIfDue(context: Context, today: LocalDate = LocalDate.now()) {
        if (!ReminderSettings.enabled) return
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (today.toEpochDay() - prefs.getLong(KEY_LAST, Long.MIN_VALUE / 2) < MIN_GAP_DAYS) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        withTimeoutOrNull(10_000) { ProfileStore.restored.first { it } } ?: return
        val chart = UserProfile.chart ?: return
        val city = PanchangSettings.city ?: return
        val place = Place(city.lat, city.lon, city.tz)
        val zone = ZoneId.of(city.tz)
        val config = UserProfile.chartConfig
        val names = PlannerText.forLanguage(AstroSettings.language).goalNames

        val goalWindows = PlannerStore.dao.goals().first().filter { !it.done }.flatMap { g ->
            val kind = runCatching { GoalKind.valueOf(g.kind) }.getOrNull()?.takeIf { it.purpose != null } ?: return@flatMap emptyList()
            PlannerRepository.load(chart, config, place, kind, today).windows
                .filter { it.tier != Tier.CAUTION }
                .map { ChartEvent.GoalWindow(g.title ?: names[kind.ordinal], it.window.start.atZone(zone).toLocalDate()) }
        }
        val range = TimeWindow(today.atStartOfDay(zone).toInstant(), today.plusDays(LOOKAHEAD_DAYS + 1).atStartOfDay(zone).toInstant())
        val mercury = TransitSearch.stations(SwissEphemeris(config), Body.MERCURY, range)
            .firstOrNull { it.kind == StationKind.RETROGRADE }?.at?.atZone(zone)?.toLocalDate()
        val event = pickEvent(today, goalWindows, mercury) ?: return

        val s = ChartEventText.forLanguage(AstroSettings.language)
        val lang = AstroSettings.language
        val date = DateTimeFormatter.ofPattern("EEE, d MMM", Locale(lang.code, "IN")).format(event.date)
        val (title, body) = when (event) {
            is ChartEvent.GoalWindow -> s.goalTitle.replace("{goal}", event.goal) to s.goalBody.replace("{date}", date)
            is ChartEvent.MercuryRetrograde -> s.mercuryTitle.replace("{date}", date) to s.mercuryBody
        }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(DailyReminder.EXTRA_OPEN_TOPIC, DailyReminder.TOPIC_TODAY)
        }
        val pending = PendingIntent.getActivity(context, NOTIFICATION_ID, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        createChannel(context)
        NotificationManagerCompat.from(context).notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(pending)
                .build(),
        )
        prefs.edit().putLong(KEY_LAST, today.toEpochDay()).apply()
    }
}

class ChartEventsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        ChartEvents.postIfDue(applicationContext)
        return Result.success()
    }
}

data class ChartEventStrings(
    val channelName: String = "Timing alerts",
    val channelDescription: String = "A heads-up when a good window for your goals opens, at most once a week.",
    val goalTitle: String = "A good time for “{goal}” is coming",
    val goalBody: String = "Your window opens on {date}. Open the planner to see the best days.",
    val mercuryTitle: String = "Mercury turns retrograde on {date}",
    val mercuryBody: String = "Sign agreements before then, or read them twice after.",
)

val ChartEventText = Localized(
    ChartEventStrings(),
    mapOf(
        Language.HINDI to ChartEventStrings("समय सूचनाएँ", "आपके लक्ष्यों का अच्छा समय शुरू होने पर सूचना, हफ़्ते में अधिकतम एक बार।",
            "“{goal}” के लिए अच्छा समय आ रहा है", "आपका समय {date} से शुरू होता है। सबसे अच्छे दिन देखने के लिए योजना खोलें।",
            "{date} को बुध वक्री होगा", "उससे पहले समझौते पर हस्ताक्षर करें, या बाद में दो बार पढ़ें।"),
        Language.BENGALI to ChartEventStrings("সময়ের সতর্কতা", "আপনার লক্ষ্যের ভালো সময় শুরু হলে খবর, সপ্তাহে বড়জোর একবার।",
            "“{goal}”-এর ভালো সময় আসছে", "আপনার সময় শুরু {date}। সেরা দিন দেখতে পরিকল্পনা খুলুন।",
            "{date} বুধ বক্রী হবে", "তার আগে চুক্তিতে সই করুন, নয়তো পরে দুবার পড়ুন।"),
        Language.TELUGU to ChartEventStrings("సమయ హెచ్చరికలు", "మీ లక్ష్యాలకు మంచి కాలం మొదలైనప్పుడు సమాచారం, వారానికి గరిష్ఠంగా ఒకసారి.",
            "“{goal}” కోసం మంచి సమయం వస్తోంది", "మీ కాలం {date} న మొదలవుతుంది. మంచి రోజులు చూడటానికి ప్రణాళిక తెరవండి.",
            "{date} న బుధుడు వక్రిస్తాడు", "అంతకు ముందే ఒప్పందాలపై సంతకం చేయండి, లేదా తర్వాత రెండుసార్లు చదవండి."),
        Language.MARATHI to ChartEventStrings("वेळेच्या सूचना", "तुमच्या ध्येयांसाठी चांगला काळ सुरू झाल्यावर सूचना, आठवड्यातून जास्तीत जास्त एकदा.",
            "“{goal}” साठी चांगली वेळ येत आहे", "तुमचा काळ {date} पासून सुरू होतो. सर्वोत्तम दिवस पाहण्यासाठी नियोजन उघडा.",
            "{date} रोजी बुध वक्री होईल", "त्याआधी करारावर सही करा, किंवा नंतर दोनदा वाचा."),
        Language.TAMIL to ChartEventStrings("நேர அறிவிப்புகள்", "உங்கள் இலக்குகளுக்கு நல்ல காலம் தொடங்கும்போது அறிவிப்பு, வாரத்திற்கு அதிகபட்சம் ஒருமுறை.",
            "“{goal}”-க்கு நல்ல நேரம் வருகிறது", "உங்கள் காலம் {date} அன்று தொடங்குகிறது. சிறந்த நாட்களைப் பார்க்கத் திட்டத்தைத் திறக்கவும்.",
            "{date} அன்று புதன் வக்கிரமாகிறார்", "அதற்கு முன் ஒப்பந்தங்களில் கையெழுத்திடுங்கள், அல்லது பிறகு இருமுறை படியுங்கள்."),
        Language.GUJARATI to ChartEventStrings("સમયની સૂચનાઓ", "તમારા લક્ષ્યોનો સારો સમય શરૂ થાય ત્યારે સૂચના, અઠવાડિયામાં વધુમાં વધુ એક વાર.",
            "“{goal}” માટે સારો સમય આવી રહ્યો છે", "તમારો સમય {date} થી શરૂ થાય છે. શ્રેષ્ઠ દિવસો જોવા આયોજન ખોલો.",
            "{date} ના રોજ બુધ વક્રી થશે", "તે પહેલાં કરાર પર સહી કરો, અથવા પછી બે વાર વાંચો."),
        Language.KANNADA to ChartEventStrings("ಸಮಯದ ಎಚ್ಚರಿಕೆಗಳು", "ನಿಮ್ಮ ಗುರಿಗಳಿಗೆ ಒಳ್ಳೆಯ ಕಾಲ ಆರಂಭವಾದಾಗ ಸೂಚನೆ, ವಾರಕ್ಕೆ ಗರಿಷ್ಠ ಒಮ್ಮೆ.",
            "“{goal}” ಗೆ ಒಳ್ಳೆಯ ಸಮಯ ಬರುತ್ತಿದೆ", "ನಿಮ್ಮ ಕಾಲ {date} ರಂದು ಆರಂಭವಾಗುತ್ತದೆ. ಉತ್ತಮ ದಿನಗಳನ್ನು ನೋಡಲು ಯೋಜನೆ ತೆರೆಯಿರಿ.",
            "{date} ರಂದು ಬುಧ ವಕ್ರಿಯಾಗುತ್ತಾನೆ", "ಅದಕ್ಕೂ ಮುನ್ನ ಒಪ್ಪಂದಗಳಿಗೆ ಸಹಿ ಮಾಡಿ, ಇಲ್ಲವೇ ನಂತರ ಎರಡು ಬಾರಿ ಓದಿ."),
        Language.MALAYALAM to ChartEventStrings("സമയ അറിയിപ്പുകൾ", "നിങ്ങളുടെ ലക്ഷ്യങ്ങൾക്ക് നല്ല കാലം തുടങ്ങുമ്പോൾ അറിയിപ്പ്, ആഴ്ചയിൽ പരമാവധി ഒരിക്കൽ.",
            "“{goal}”-ന് നല്ല സമയം വരുന്നു", "നിങ്ങളുടെ കാലം {date} ന് തുടങ്ങുന്നു. മികച്ച ദിവസങ്ങൾ കാണാൻ ആസൂത്രണം തുറക്കുക.",
            "{date} ന് ബുധൻ വക്രത്തിലാകും", "അതിന് മുമ്പ് കരാറുകൾ ഒപ്പിടുക, അല്ലെങ്കിൽ പിന്നീട് രണ്ടുതവണ വായിക്കുക."),
        Language.PUNJABI to ChartEventStrings("ਸਮੇਂ ਦੀਆਂ ਸੂਚਨਾਵਾਂ", "ਤੁਹਾਡੇ ਟੀਚਿਆਂ ਦਾ ਚੰਗਾ ਸਮਾਂ ਸ਼ੁਰੂ ਹੋਣ 'ਤੇ ਸੂਚਨਾ, ਹਫ਼ਤੇ ਵਿੱਚ ਵੱਧ ਤੋਂ ਵੱਧ ਇੱਕ ਵਾਰ।",
            "“{goal}” ਲਈ ਚੰਗਾ ਸਮਾਂ ਆ ਰਿਹਾ ਹੈ", "ਤੁਹਾਡਾ ਸਮਾਂ {date} ਤੋਂ ਸ਼ੁਰੂ ਹੁੰਦਾ ਹੈ। ਸਭ ਤੋਂ ਵਧੀਆ ਦਿਨ ਵੇਖਣ ਲਈ ਯੋਜਨਾ ਖੋਲ੍ਹੋ।",
            "{date} ਨੂੰ ਬੁੱਧ ਵੱਕਰੀ ਹੋਵੇਗਾ", "ਉਸ ਤੋਂ ਪਹਿਲਾਂ ਸਮਝੌਤਿਆਂ 'ਤੇ ਦਸਤਖ਼ਤ ਕਰੋ, ਜਾਂ ਬਾਅਦ ਵਿੱਚ ਦੋ ਵਾਰ ਪੜ੍ਹੋ।"),
        Language.ODIA to ChartEventStrings("ସମୟ ସୂଚନା", "ଆପଣଙ୍କ ଲକ୍ଷ୍ୟର ଭଲ ସମୟ ଆରମ୍ଭ ହେଲେ ସୂଚନା, ସପ୍ତାହରେ ସର୍ବାଧିକ ଥରେ।",
            "“{goal}” ପାଇଁ ଭଲ ସମୟ ଆସୁଛି", "ଆପଣଙ୍କ ସମୟ {date} ରୁ ଆରମ୍ଭ। ସର୍ବୋତ୍ତମ ଦିନ ଦେଖିବାକୁ ଯୋଜନା ଖୋଲନ୍ତୁ।",
            "{date} ରେ ବୁଧ ବକ୍ରୀ ହେବେ", "ତା' ପୂର୍ବରୁ ଚୁକ୍ତିରେ ଦସ୍ତଖତ କରନ୍ତୁ, ନଚେତ୍ ପରେ ଦୁଇଥର ପଢ଼ନ୍ତୁ।"),
    ),
)
