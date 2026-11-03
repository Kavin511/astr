package com.astroveda.app.ui.language

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.l10n.Localized

data class LanguageStrings(
    val chooseLanguage: String = "Choose language",
    val switchDescription: String = "Language: {language}. Tap to change.",
)

val LanguageText = Localized(
    LanguageStrings(),
    mapOf(
        Language.HINDI to LanguageStrings("भाषा चुनें", "भाषा: {language}। बदलने के लिए टैप करें।"),
        Language.BENGALI to LanguageStrings("ভাষা বেছে নিন", "ভাষা: {language}। বদলাতে ট্যাপ করুন।"),
        Language.TELUGU to LanguageStrings("భాషను ఎంచుకోండి", "భాష: {language}. మార్చడానికి నొక్కండి."),
        Language.MARATHI to LanguageStrings("भाषा निवडा", "भाषा: {language}. बदलण्यासाठी टॅप करा."),
        Language.TAMIL to LanguageStrings("மொழியைத் தேர்ந்தெடுக்கவும்", "மொழி: {language}. மாற்ற தட்டவும்."),
        Language.GUJARATI to LanguageStrings("ભાષા પસંદ કરો", "ભાષા: {language}. બદલવા ટૅપ કરો."),
        Language.KANNADA to LanguageStrings("ಭಾಷೆಯನ್ನು ಆಯ್ಕೆಮಾಡಿ", "ಭಾಷೆ: {language}. ಬದಲಿಸಲು ಟ್ಯಾಪ್ ಮಾಡಿ."),
        Language.MALAYALAM to LanguageStrings("ഭാഷ തിരഞ്ഞെടുക്കുക", "ഭാഷ: {language}. മാറ്റാൻ ടാപ്പ് ചെയ്യുക."),
        Language.PUNJABI to LanguageStrings("ਭਾਸ਼ਾ ਚੁਣੋ", "ਭਾਸ਼ਾ: {language}। ਬਦਲਣ ਲਈ ਟੈਪ ਕਰੋ।"),
        Language.ODIA to LanguageStrings("ଭାଷା ବାଛନ୍ତୁ", "ଭାଷା: {language}। ବଦଳାଇବାକୁ ଟାପ୍ କରନ୍ତୁ।"),
    ),
)
