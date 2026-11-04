package com.astroveda.app.notif

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.l10n.Localized

/** Copy for the daily-reminder notification and its channel. */
data class ReminderStrings(
    val channelName: String = "Daily horoscope",
    val channelDescription: String = "A gentle daily nudge to read today's horoscope.",
    val morningTitle: String = "Good morning, {name}",
    val afternoonTitle: String = "Good afternoon, {name}",
    val eveningTitle: String = "Good evening, {name}",
    val anytimeTitle: String = "Namaste, {name}",
    val untitled: String = "Your horoscope is ready",
    val body: String = "Tap to read what today holds for you.",
)

/** Greeting band for the hour the reminder is posted (0..23). */
internal enum class ReminderGreeting(val emoji: String) {
    MORNING("☀️"), AFTERNOON("🌤️"), EVENING("🌙"), ANYTIME("🌙");

    companion object {
        fun forHour(hour: Int): ReminderGreeting = when (hour) {
            in 4..11 -> MORNING
            in 12..16 -> AFTERNOON
            in 17..21 -> EVENING
            else -> ANYTIME
        }
    }
}

/** Notification title for [name] (blank or null: no greeting) posted at [hour]. */
internal fun reminderTitle(s: ReminderStrings, name: String?, hour: Int): String {
    val greeting = ReminderGreeting.forHour(hour)
    if (name.isNullOrBlank()) return "${s.untitled} ${greeting.emoji}"
    val template = when (greeting) {
        ReminderGreeting.MORNING -> s.morningTitle
        ReminderGreeting.AFTERNOON -> s.afternoonTitle
        ReminderGreeting.EVENING -> s.eveningTitle
        ReminderGreeting.ANYTIME -> s.anytimeTitle
    }
    return "${template.replace("{name}", name.trim())} ${greeting.emoji}"
}

val ReminderText = Localized(
    ReminderStrings(),
    mapOf(
        Language.HINDI to ReminderStrings(
            channelName = "दैनिक राशिफल",
            channelDescription = "आज का राशिफल पढ़ने के लिए रोज़ एक हल्की-सी याद।",
            morningTitle = "सुप्रभात, {name}",
            afternoonTitle = "शुभ दोपहर, {name}",
            eveningTitle = "शुभ संध्या, {name}",
            anytimeTitle = "नमस्ते, {name}",
            untitled = "आपका राशिफल तैयार है",
            body = "देखें, आज का दिन आपके लिए क्या लेकर आया है।",
        ),
        Language.BENGALI to ReminderStrings(
            channelName = "দৈনিক রাশিফল",
            channelDescription = "আজকের রাশিফল পড়ার জন্য প্রতিদিনের একটি ছোট্ট মনে করিয়ে দেওয়া।",
            morningTitle = "সুপ্রভাত, {name}",
            afternoonTitle = "শুভ অপরাহ্ন, {name}",
            eveningTitle = "শুভ সন্ধ্যা, {name}",
            anytimeTitle = "নমস্কার, {name}",
            untitled = "আপনার রাশিফল তৈরি",
            body = "আজকের দিন আপনার জন্য কী নিয়ে এসেছে, ট্যাপ করে পড়ুন।",
        ),
        Language.TELUGU to ReminderStrings(
            channelName = "రోజువారీ రాశిఫలం",
            channelDescription = "ఈరోజు రాశిఫలం చదవమని రోజూ ఒక సున్నితమైన గుర్తు.",
            morningTitle = "శుభోదయం, {name}",
            afternoonTitle = "శుభ మధ్యాహ్నం, {name}",
            eveningTitle = "శుభ సాయంత్రం, {name}",
            anytimeTitle = "నమస్కారం, {name}",
            untitled = "మీ రాశిఫలం సిద్ధంగా ఉంది",
            body = "ఈరోజు మీకోసం ఏమి ఉందో చదవడానికి ట్యాప్ చేయండి.",
        ),
        Language.MARATHI to ReminderStrings(
            channelName = "दैनिक राशिभविष्य",
            channelDescription = "आजचे राशिभविष्य वाचण्यासाठी रोजची एक हलकी आठवण.",
            morningTitle = "सुप्रभात, {name}",
            afternoonTitle = "शुभ दुपार, {name}",
            eveningTitle = "शुभ संध्याकाळ, {name}",
            anytimeTitle = "नमस्कार, {name}",
            untitled = "तुमचे राशिभविष्य तयार आहे",
            body = "आजचा दिवस तुमच्यासाठी काय घेऊन आला आहे ते वाचण्यासाठी टॅप करा.",
        ),
        Language.TAMIL to ReminderStrings(
            channelName = "தினசரி ராசிபலன்",
            channelDescription = "இன்றைய ராசிபலனைப் படிக்க தினமும் ஒரு மென்மையான நினைவூட்டல்.",
            morningTitle = "காலை வணக்கம், {name}",
            afternoonTitle = "மதிய வணக்கம், {name}",
            eveningTitle = "மாலை வணக்கம், {name}",
            anytimeTitle = "வணக்கம், {name}",
            untitled = "உங்கள் ராசிபலன் தயார்",
            body = "இன்று உங்களுக்கு என்ன காத்திருக்கிறது என்பதைப் படிக்கத் தட்டவும்.",
        ),
        Language.GUJARATI to ReminderStrings(
            channelName = "દૈનિક રાશિફળ",
            channelDescription = "આજનું રાશિફળ વાંચવા માટે રોજની એક હળવી યાદ.",
            morningTitle = "સુપ્રભાત, {name}",
            afternoonTitle = "શુભ બપોર, {name}",
            eveningTitle = "શુભ સાંજ, {name}",
            anytimeTitle = "નમસ્તે, {name}",
            untitled = "તમારું રાશિફળ તૈયાર છે",
            body = "આજનો દિવસ તમારા માટે શું લાવ્યો છે તે વાંચવા ટૅપ કરો.",
        ),
        Language.KANNADA to ReminderStrings(
            channelName = "ದೈನಂದಿನ ರಾಶಿಫಲ",
            channelDescription = "ಇಂದಿನ ರಾಶಿಫಲ ಓದಲು ಪ್ರತಿದಿನ ಒಂದು ಮೃದುವಾದ ನೆನಪು.",
            morningTitle = "ಶುಭೋದಯ, {name}",
            afternoonTitle = "ಶುಭ ಮಧ್ಯಾಹ್ನ, {name}",
            eveningTitle = "ಶುಭ ಸಂಜೆ, {name}",
            anytimeTitle = "ನಮಸ್ಕಾರ, {name}",
            untitled = "ನಿಮ್ಮ ರಾಶಿಫಲ ಸಿದ್ಧವಾಗಿದೆ",
            body = "ಇಂದು ನಿಮಗಾಗಿ ಏನಿದೆ ಎಂದು ಓದಲು ಟ್ಯಾಪ್ ಮಾಡಿ.",
        ),
        Language.MALAYALAM to ReminderStrings(
            channelName = "ദിനഫലം",
            channelDescription = "ഇന്നത്തെ ഫലം വായിക്കാൻ ദിവസവും ഒരു സൗമ്യമായ ഓർമ്മപ്പെടുത്തൽ.",
            morningTitle = "സുപ്രഭാതം, {name}",
            afternoonTitle = "ശുഭ മദ്ധ്യാഹ്നം, {name}",
            eveningTitle = "ശുഭ സന്ധ്യ, {name}",
            anytimeTitle = "നമസ്കാരം, {name}",
            untitled = "നിങ്ങളുടെ ദിനഫലം തയ്യാർ",
            body = "ഇന്ന് നിങ്ങൾക്കായി എന്താണുള്ളതെന്ന് വായിക്കാൻ ടാപ്പ് ചെയ്യുക.",
        ),
        Language.PUNJABI to ReminderStrings(
            channelName = "ਰੋਜ਼ਾਨਾ ਰਾਸ਼ੀਫਲ",
            channelDescription = "ਅੱਜ ਦਾ ਰਾਸ਼ੀਫਲ ਪੜ੍ਹਨ ਲਈ ਰੋਜ਼ ਦੀ ਇੱਕ ਨਰਮ ਯਾਦ।",
            morningTitle = "ਸ਼ੁਭ ਸਵੇਰ, {name}",
            afternoonTitle = "ਸ਼ੁਭ ਦੁਪਹਿਰ, {name}",
            eveningTitle = "ਸ਼ੁਭ ਸ਼ਾਮ, {name}",
            anytimeTitle = "ਸਤਿ ਸ੍ਰੀ ਅਕਾਲ, {name}",
            untitled = "ਤੁਹਾਡਾ ਰਾਸ਼ੀਫਲ ਤਿਆਰ ਹੈ",
            body = "ਅੱਜ ਦਾ ਦਿਨ ਤੁਹਾਡੇ ਲਈ ਕੀ ਲੈ ਕੇ ਆਇਆ ਹੈ, ਪੜ੍ਹਨ ਲਈ ਟੈਪ ਕਰੋ।",
        ),
        Language.ODIA to ReminderStrings(
            channelName = "ଦୈନିକ ରାଶିଫଳ",
            channelDescription = "ଆଜିର ରାଶିଫଳ ପଢ଼ିବା ପାଇଁ ପ୍ରତିଦିନ ଏକ ମୃଦୁ ସ୍ମାରକ।",
            morningTitle = "ସୁପ୍ରଭାତ, {name}",
            afternoonTitle = "ଶୁଭ ଅପରାହ୍ନ, {name}",
            eveningTitle = "ଶୁଭ ସନ୍ଧ୍ୟା, {name}",
            anytimeTitle = "ନମସ୍କାର, {name}",
            untitled = "ଆପଣଙ୍କ ରାଶିଫଳ ପ୍ରସ୍ତୁତ",
            body = "ଆଜି ଆପଣଙ୍କ ପାଇଁ କ'ଣ ଅଛି ପଢ଼ିବାକୁ ଟାପ୍ କରନ୍ତୁ।",
        ),
    ),
)
