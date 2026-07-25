package com.astroveda.app.ui

import androidx.compose.runtime.Composable
import com.astroveda.app.data.AstroSettings

/**
 * Lightweight, Compose-native UI-string localization.
 *
 * Why not Android `strings.xml` + per-app locales? That route needs an
 * AppCompat migration (this app is a plain `ComponentActivity` on a framework
 * theme) and an Activity recreate on every switch. Here the chosen language is
 * already a Compose-observable [AstroSettings.language]; reading it inside a
 * composable recomposes the whole UI instantly when the user switches — no
 * Activity restart, no theme risk.
 *
 * Add a language by writing another [AppStrings] instance and mapping it in
 * [forLanguage]. Anything not yet translated falls back to English, so partial
 * coverage degrades gracefully rather than showing blanks.
 */
data class AppStrings(
    // Bottom navigation
    val navAstrologers: String = "Astrologers",
    val navReadings: String = "Readings",
    val navMatch: String = "Match",
    val navKundli: String = "Kundli",
    val navProfile: String = "Profile",
    // Common
    val back: String = "Back",
    val cancel: String = "Cancel",
    val ok: String = "OK",
    val listen: String = "Listen",
    val share: String = "Share",
    val tryAgain: String = "Try again",
    // Home
    val homeTitle: String = "Talk to an astrologer",
    val homeSubtitle: String = "Warm, honest guidance — in your language.",
    val todaysHoroscope: String = "Today's horoscope",
    val addBirthToUnlock: String = "Add your birth details to unlock your daily reading",
    // Readings
    val readingsTitle: String = "Your readings",
    val readingsSubtitle: String = "Personalised guidance drawn from your Vedic birth chart.",
    val secHoroscope: String = "Horoscope",
    val secYourLife: String = "Your life",
    val secHighlights: String = "Highlights",
    // Kundli
    val kundliTitle: String = "Kundli",
    val kundliSubtitle: String = "Your Vedic birth chart, in detail.",
    val editBirthDetails: String = "Edit birth details",
    val castKundli: String = "Cast Kundli",
    val yourBasics: String = "Your basics",
    val tabPredictions: String = "Predictions",
    val tabChart: String = "Chart",
    val tabPlanets: String = "Planets",
    val tabDasha: String = "Dasha",
    val tabDivisional: String = "Divisional",
    val lifePredictions: String = "Life predictions",
    val chartHighlights: String = "Chart highlights",
    // Birth form
    val birthDetails: String = "Birth details",
    val nameOptional: String = "Name (optional)",
    val dateOfBirth: String = "Date of birth",
    val selectDate: String = "Select date",
    val timeOfBirth: String = "Time of birth",
    val selectTime: String = "Select time",
    val dontKnowTime: String = "I don't know my exact birth time",
    val placeOfBirth: String = "Place of birth",
    // Match
    val matchTitle: String = "Kundli Matching",
    // Profile
    val profileTitle: String = "Profile",
    val signIn: String = "Sign in",
    val signOut: String = "Sign out",
    val wallet: String = "Wallet",
    val settings: String = "Settings",
    val about: String = "About",
    val deleteAccount: String = "Delete account",
)

private val EN = AppStrings()

private val HI = AppStrings(
    navAstrologers = "ज्योतिषी",
    navReadings = "राशिफल",
    navMatch = "मिलान",
    navKundli = "कुंडली",
    navProfile = "प्रोफ़ाइल",
    back = "वापस",
    cancel = "रद्द करें",
    ok = "ठीक है",
    listen = "सुनें",
    share = "साझा करें",
    tryAgain = "पुनः प्रयास करें",
    homeTitle = "ज्योतिषी से बात करें",
    homeSubtitle = "आपकी भाषा में सहज, ईमानदार मार्गदर्शन।",
    todaysHoroscope = "आज का राशिफल",
    addBirthToUnlock = "अपना दैनिक राशिफल पाने के लिए जन्म विवरण जोड़ें",
    readingsTitle = "आपका राशिफल",
    readingsSubtitle = "आपकी वैदिक जन्म कुंडली से तैयार व्यक्तिगत मार्गदर्शन।",
    secHoroscope = "राशिफल",
    secYourLife = "आपका जीवन",
    secHighlights = "मुख्य बातें",
    kundliTitle = "कुंडली",
    kundliSubtitle = "आपकी वैदिक जन्म कुंडली, विस्तार से।",
    editBirthDetails = "जन्म विवरण संपादित करें",
    castKundli = "कुंडली बनाएं",
    yourBasics = "आपकी मूल बातें",
    tabPredictions = "भविष्यवाणी",
    tabChart = "चार्ट",
    tabPlanets = "ग्रह",
    tabDasha = "दशा",
    tabDivisional = "वर्ग",
    lifePredictions = "जीवन की भविष्यवाणी",
    chartHighlights = "कुंडली की मुख्य बातें",
    birthDetails = "जन्म विवरण",
    nameOptional = "नाम (वैकल्पिक)",
    dateOfBirth = "जन्म तिथि",
    selectDate = "तिथि चुनें",
    timeOfBirth = "जन्म समय",
    selectTime = "समय चुनें",
    dontKnowTime = "मुझे अपना सटीक जन्म समय नहीं पता",
    placeOfBirth = "जन्म स्थान",
    matchTitle = "कुंडली मिलान",
    profileTitle = "प्रोफ़ाइल",
    signIn = "साइन इन करें",
    signOut = "साइन आउट करें",
    wallet = "वॉलेट",
    settings = "सेटिंग्स",
    about = "परिचय",
    deleteAccount = "खाता हटाएं",
)

/** Resolve the string table for [lang]; untranslated languages fall back to English. */
fun forLanguage(lang: AstroSettings.Language): AppStrings = when (lang) {
    AstroSettings.Language.ENGLISH -> EN
    AstroSettings.Language.HINDI -> HI
    else -> EN
}

/**
 * The active string table. Reads [AstroSettings.language] (a Compose-observable
 * state) so every caller recomposes the instant the user switches language.
 */
@Composable
fun strings(): AppStrings = forLanguage(AstroSettings.language)
