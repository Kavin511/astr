package com.astroveda.app.ui.onboarding

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.l10n.Localized

data class OnboardingLanguageStrings(
    val welcome: String = "Welcome to JeeveAstro",
    val choosePrompt: String = "अपनी भाषा चुनें  ·  Choose your language",
)

val OnboardingLanguageText = Localized(
    OnboardingLanguageStrings(),
    mapOf(
        Language.HINDI to OnboardingLanguageStrings("JeeveAstro में आपका स्वागत है", "अपनी भाषा चुनें"),
        Language.BENGALI to OnboardingLanguageStrings("JeeveAstro-তে স্বাগতম", "আপনার ভাষা বেছে নিন"),
        Language.TELUGU to OnboardingLanguageStrings("JeeveAstro కు స్వాగతం", "మీ భాషను ఎంచుకోండి"),
        Language.MARATHI to OnboardingLanguageStrings("JeeveAstro मध्ये आपले स्वागत आहे", "तुमची भाषा निवडा"),
        Language.TAMIL to OnboardingLanguageStrings("JeeveAstro-க்கு வரவேற்கிறோம்", "உங்கள் மொழியைத் தேர்ந்தெடுக்கவும்"),
        Language.GUJARATI to OnboardingLanguageStrings("JeeveAstro માં આપનું સ્વાગત છે", "તમારી ભાષા પસંદ કરો"),
        Language.KANNADA to OnboardingLanguageStrings("JeeveAstro ಗೆ ಸ್ವಾಗತ", "ನಿಮ್ಮ ಭಾಷೆಯನ್ನು ಆಯ್ಕೆಮಾಡಿ"),
        Language.MALAYALAM to OnboardingLanguageStrings("JeeveAstro-ലേക്ക് സ്വാഗതം", "നിങ്ങളുടെ ഭാഷ തിരഞ്ഞെടുക്കുക"),
        Language.PUNJABI to OnboardingLanguageStrings("JeeveAstro ਵਿੱਚ ਤੁਹਾਡਾ ਸਵਾਗਤ ਹੈ", "ਆਪਣੀ ਭਾਸ਼ਾ ਚੁਣੋ"),
        Language.ODIA to OnboardingLanguageStrings("JeeveAstro କୁ ସ୍ୱାଗତ", "ଆପଣଙ୍କ ଭାଷା ବାଛନ୍ତୁ"),
    ),
)

fun pickerLanguage(saved: Language, deviceLanguageCode: String?): Language =
    if (saved != Language.ENGLISH) saved
    else Language.entries.firstOrNull { it.code == deviceLanguageCode } ?: saved
