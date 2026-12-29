package com.astroveda.app.ui.onboarding

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.l10n.Localized

/** Copy for the first-run walkthrough. The life timeline slide reuses the timeline's own title and intro. */
data class WalkthroughStrings(
    val matchTitle: String = "Marriage matching",
    val matchBody: String =
        "Compare two birth charts: Guna Milan gives a score out of 36, along with a Mangal Dosha check.",
    val startTitle: String = "Start with your birth details",
    val startBody: String = "Add your birth date, time and place to see your own chart and timeline.",
    val skip: String = "Skip",
    val next: String = "Next",
    val getStarted: String = "Get started",
)

val WalkthroughText = Localized(
    WalkthroughStrings(),
    mapOf(
        Language.HINDI to WalkthroughStrings(
            matchTitle = "विवाह मिलान",
            matchBody = "दो कुंडलियों की तुलना करें: गुण मिलान 36 में से अंक देता है, साथ में मंगल दोष की जाँच।",
            startTitle = "अपने जन्म विवरण से शुरू करें",
            startBody = "अपनी कुंडली और समयरेखा देखने के लिए जन्म तारीख, समय और स्थान जोड़ें।",
            skip = "छोड़ें",
            next = "आगे",
            getStarted = "शुरू करें",
        ),
        Language.BENGALI to WalkthroughStrings(
            matchTitle = "বিবাহ মিলন",
            matchBody = "দুটি কোষ্ঠী মিলিয়ে দেখুন: গুণ মিলনে 36-এর মধ্যে নম্বর, সঙ্গে মঙ্গল দোষ যাচাই।",
            startTitle = "আপনার জন্মের বিবরণ দিয়ে শুরু করুন",
            startBody = "নিজের কোষ্ঠী ও সময়রেখা দেখতে জন্মের তারিখ, সময় ও স্থান দিন।",
            skip = "এড়িয়ে যান",
            next = "পরবর্তী",
            getStarted = "শুরু করুন",
        ),
        Language.TELUGU to WalkthroughStrings(
            matchTitle = "వివాహ పొంతన",
            matchBody = "రెండు జాతకాలను పోల్చండి: గుణ మేళనం 36కి స్కోరు ఇస్తుంది, కుజ దోష పరిశీలన కూడా ఉంటుంది.",
            startTitle = "మీ జనన వివరాలతో ప్రారంభించండి",
            startBody = "మీ జాతకం, కాలరేఖ చూడటానికి పుట్టిన తేదీ, సమయం, ప్రదేశం జోడించండి.",
            skip = "దాటవేయి",
            next = "తర్వాత",
            getStarted = "ప్రారంభించండి",
        ),
        Language.MARATHI to WalkthroughStrings(
            matchTitle = "विवाह जुळवणी",
            matchBody = "दोन कुंडल्यांची तुलना करा: गुण मिलन 36 पैकी गुण देते, सोबत मंगळ दोष तपासणी.",
            startTitle = "तुमच्या जन्म तपशीलापासून सुरुवात करा",
            startBody = "तुमची कुंडली आणि कालरेखा पाहण्यासाठी जन्म तारीख, वेळ आणि ठिकाण भरा.",
            skip = "वगळा",
            next = "पुढे",
            getStarted = "सुरू करा",
        ),
        Language.TAMIL to WalkthroughStrings(
            matchTitle = "திருமணப் பொருத்தம்",
            matchBody = "இரண்டு ஜாதகங்களை ஒப்பிடுங்கள்: குண மிலன் 36-க்கு மதிப்பெண் தரும், செவ்வாய் தோஷச் சோதனையும் உண்டு.",
            startTitle = "உங்கள் பிறப்பு விவரங்களுடன் தொடங்குங்கள்",
            startBody = "உங்கள் ஜாதகத்தையும் காலவரிசையையும் காண பிறந்த தேதி, நேரம், இடத்தைச் சேர்க்கவும்.",
            skip = "தவிர்",
            next = "அடுத்து",
            getStarted = "தொடங்கு",
        ),
        Language.GUJARATI to WalkthroughStrings(
            matchTitle = "લગ્ન મેળાપક",
            matchBody = "બે કુંડળીઓ સરખાવો: ગુણ મિલન 36 માંથી ગુણ આપે છે, સાથે મંગળ દોષની તપાસ.",
            startTitle = "તમારી જન્મ વિગતોથી શરૂ કરો",
            startBody = "તમારી કુંડળી અને સમયરેખા જોવા જન્મ તારીખ, સમય અને સ્થળ ઉમેરો.",
            skip = "છોડો",
            next = "આગળ",
            getStarted = "શરૂ કરો",
        ),
        Language.KANNADA to WalkthroughStrings(
            matchTitle = "ವಿವಾಹ ಹೊಂದಾಣಿಕೆ",
            matchBody = "ಎರಡು ಜಾತಕಗಳನ್ನು ಹೋಲಿಸಿ: ಗುಣ ಮಿಲನ 36 ಕ್ಕೆ ಅಂಕ ನೀಡುತ್ತದೆ, ಕುಜ ದೋಷ ಪರಿಶೀಲನೆಯೂ ಇದೆ.",
            startTitle = "ನಿಮ್ಮ ಜನ್ಮ ವಿವರಗಳಿಂದ ಆರಂಭಿಸಿ",
            startBody = "ನಿಮ್ಮ ಜಾತಕ ಮತ್ತು ಕಾಲರೇಖೆ ನೋಡಲು ಹುಟ್ಟಿದ ದಿನಾಂಕ, ಸಮಯ ಮತ್ತು ಸ್ಥಳ ಸೇರಿಸಿ.",
            skip = "ಬಿಟ್ಟುಬಿಡಿ",
            next = "ಮುಂದೆ",
            getStarted = "ಪ್ರಾರಂಭಿಸಿ",
        ),
        Language.MALAYALAM to WalkthroughStrings(
            matchTitle = "വിവാഹപ്പൊരുത്തം",
            matchBody = "രണ്ട് ജാതകങ്ങൾ താരതമ്യം ചെയ്യൂ: ഗുണ മിലൻ 36-ൽ സ്കോർ നൽകും, ചൊവ്വാദോഷ പരിശോധനയും ഉണ്ട്.",
            startTitle = "നിങ്ങളുടെ ജനന വിവരങ്ങളിൽ നിന്ന് തുടങ്ങൂ",
            startBody = "നിങ്ങളുടെ ജാതകവും ടൈംലൈനും കാണാൻ ജനനത്തീയതി, സമയം, സ്ഥലം എന്നിവ ചേർക്കൂ.",
            skip = "ഒഴിവാക്കുക",
            next = "അടുത്തത്",
            getStarted = "തുടങ്ങാം",
        ),
        Language.PUNJABI to WalkthroughStrings(
            matchTitle = "ਵਿਆਹ ਮਿਲਾਨ",
            matchBody = "ਦੋ ਕੁੰਡਲੀਆਂ ਦੀ ਤੁਲਨਾ ਕਰੋ: ਗੁਣ ਮਿਲਾਨ 36 ਵਿੱਚੋਂ ਅੰਕ ਦਿੰਦਾ ਹੈ, ਨਾਲ ਮੰਗਲ ਦੋਸ਼ ਦੀ ਜਾਂਚ।",
            startTitle = "ਆਪਣੇ ਜਨਮ ਵੇਰਵਿਆਂ ਤੋਂ ਸ਼ੁਰੂ ਕਰੋ",
            startBody = "ਆਪਣੀ ਕੁੰਡਲੀ ਅਤੇ ਸਮਾਂਰੇਖਾ ਦੇਖਣ ਲਈ ਜਨਮ ਤਾਰੀਖ, ਸਮਾਂ ਅਤੇ ਸਥਾਨ ਜੋੜੋ।",
            skip = "ਛੱਡੋ",
            next = "ਅੱਗੇ",
            getStarted = "ਸ਼ੁਰੂ ਕਰੋ",
        ),
        Language.ODIA to WalkthroughStrings(
            matchTitle = "ବିବାହ ମେଳକ",
            matchBody = "ଦୁଇଟି ଜାତକ ତୁଳନା କରନ୍ତୁ: ଗୁଣ ମିଳନ 36 ରୁ ଅଙ୍କ ଦିଏ, ସହିତ ମଙ୍ଗଳ ଦୋଷ ଯାଞ୍ଚ।",
            startTitle = "ଆପଣଙ୍କ ଜନ୍ମ ବିବରଣୀରୁ ଆରମ୍ଭ କରନ୍ତୁ",
            startBody = "ଆପଣଙ୍କ ଜାତକ ଓ ସମୟରେଖା ଦେଖିବାକୁ ଜନ୍ମ ତାରିଖ, ସମୟ ଓ ସ୍ଥାନ ଯୋଡ଼ନ୍ତୁ।",
            skip = "ଛାଡ଼ନ୍ତୁ",
            next = "ପରବର୍ତ୍ତୀ",
            getStarted = "ଆରମ୍ଭ କରନ୍ତୁ",
        ),
    ),
)
