package com.astroveda.app.ui.match

import com.astroveda.app.data.AstroSettings.Language
import com.astroveda.app.ui.l10n.Localized

/** Copy for entering a match side by birth star and rasi only. */
data class StarMatchStrings(
    val chip: String = "Star and rasi only",
    val star: String = "Birth star (nakshatra)",
    val rasi: String = "Moon sign (rasi)",
    val pickStar: String = "Pick the birth star to choose its rasi.",
    val skipped: String = "Not checked without birth details: Mangal Dosha and the full Guna Milan (36 points). Enter the date, time and place of birth for both people to see them.",
)

val StarMatchText = Localized(
    StarMatchStrings(),
    mapOf(
        Language.HINDI to StarMatchStrings(
            chip = "केवल नक्षत्र और राशि",
            star = "जन्म नक्षत्र",
            rasi = "चंद्र राशि",
            pickStar = "राशि चुनने के लिए पहले जन्म नक्षत्र चुनें।",
            skipped = "जन्म विवरण के बिना जाँच नहीं हुई: मंगल दोष और पूरा गुण मिलान (36 अंक)। इन्हें देखने के लिए दोनों का जन्म दिन, समय और स्थान भरें।",
        ),
        Language.BENGALI to StarMatchStrings(
            chip = "শুধু নক্ষত্র ও রাশি",
            star = "জন্ম নক্ষত্র",
            rasi = "চন্দ্র রাশি",
            pickStar = "রাশি বাছতে আগে জন্ম নক্ষত্র বাছুন।",
            skipped = "জন্মের বিবরণ ছাড়া যাচাই হয়নি: মঙ্গল দোষ ও পূর্ণ গুণ মিলন (36 নম্বর)। এগুলি দেখতে দুজনের জন্মের তারিখ, সময় ও স্থান দিন।",
        ),
        Language.TELUGU to StarMatchStrings(
            chip = "నక్షత్రం, రాశి మాత్రమే",
            star = "జన్మ నక్షత్రం",
            rasi = "చంద్ర రాశి",
            pickStar = "రాశిని ఎంచుకోవడానికి ముందు జన్మ నక్షత్రాన్ని ఎంచుకోండి.",
            skipped = "జనన వివరాలు లేకుండా పరిశీలించనివి: కుజ దోషం, పూర్తి గుణ మిలనం (36 పాయింట్లు). వాటిని చూడటానికి ఇద్దరి పుట్టిన తేదీ, సమయం, ప్రదేశం ఇవ్వండి.",
        ),
        Language.MARATHI to StarMatchStrings(
            chip = "फक्त नक्षत्र आणि राशी",
            star = "जन्म नक्षत्र",
            rasi = "चंद्र राशी",
            pickStar = "राशी निवडण्यासाठी आधी जन्म नक्षत्र निवडा.",
            skipped = "जन्म तपशिलांशिवाय तपासले नाही: मंगळ दोष आणि पूर्ण गुण मिलन (36 गुण). ते पाहण्यासाठी दोघांची जन्म तारीख, वेळ आणि ठिकाण भरा.",
        ),
        Language.TAMIL to StarMatchStrings(
            chip = "நட்சத்திரம், ராசி மட்டும்",
            star = "ஜென்ம நட்சத்திரம்",
            rasi = "சந்திர ராசி",
            pickStar = "ராசியைத் தேர்ந்தெடுக்க முதலில் நட்சத்திரத்தைத் தேர்ந்தெடுக்கவும்.",
            skipped = "பிறப்பு விவரங்கள் இல்லாமல் பார்க்க முடியாதவை: செவ்வாய் தோஷம், முழு அஷ்டகூட குணப் பொருத்தம் (36 புள்ளிகள்). அவற்றைப் பார்க்க இருவரின் பிறந்த தேதி, நேரம், இடம் ஆகியவற்றை உள்ளிடவும்.",
        ),
        Language.GUJARATI to StarMatchStrings(
            chip = "ફક્ત નક્ષત્ર અને રાશિ",
            star = "જન્મ નક્ષત્ર",
            rasi = "ચંદ્ર રાશિ",
            pickStar = "રાશિ પસંદ કરવા પહેલાં જન્મ નક્ષત્ર પસંદ કરો.",
            skipped = "જન્મ વિગતો વિના તપાસ્યા નથી: મંગળ દોષ અને પૂરો ગુણ મિલાન (36 ગુણ). તે જોવા માટે બંનેની જન્મ તારીખ, સમય અને સ્થળ ભરો.",
        ),
        Language.KANNADA to StarMatchStrings(
            chip = "ನಕ್ಷತ್ರ ಮತ್ತು ರಾಶಿ ಮಾತ್ರ",
            star = "ಜನ್ಮ ನಕ್ಷತ್ರ",
            rasi = "ಚಂದ್ರ ರಾಶಿ",
            pickStar = "ರಾಶಿ ಆಯ್ಕೆಮಾಡಲು ಮೊದಲು ಜನ್ಮ ನಕ್ಷತ್ರವನ್ನು ಆಯ್ಕೆಮಾಡಿ.",
            skipped = "ಜನ್ಮ ವಿವರಗಳಿಲ್ಲದೆ ಪರಿಶೀಲಿಸಿಲ್ಲ: ಕುಜ ದೋಷ ಮತ್ತು ಪೂರ್ಣ ಗುಣ ಮಿಲನ (36 ಅಂಕ). ಅವನ್ನು ನೋಡಲು ಇಬ್ಬರ ಜನ್ಮ ದಿನಾಂಕ, ಸಮಯ ಮತ್ತು ಸ್ಥಳ ನೀಡಿ.",
        ),
        Language.MALAYALAM to StarMatchStrings(
            chip = "നക്ഷത്രവും രാശിയും മാത്രം",
            star = "ജന്മ നക്ഷത്രം",
            rasi = "ചന്ദ്ര രാശി",
            pickStar = "രാശി തിരഞ്ഞെടുക്കാൻ ആദ്യം ജന്മ നക്ഷത്രം തിരഞ്ഞെടുക്കുക.",
            skipped = "ജനന വിവരങ്ങളില്ലാതെ പരിശോധിച്ചിട്ടില്ല: ചൊവ്വാ ദോഷം, പൂർണ ഗുണ മിലനം (36 പോയിന്റ്). അവ കാണാൻ ഇരുവരുടെയും ജനന തീയതി, സമയം, സ്ഥലം നൽകുക.",
        ),
        Language.PUNJABI to StarMatchStrings(
            chip = "ਸਿਰਫ਼ ਨਕਸ਼ਤਰ ਅਤੇ ਰਾਸ਼ੀ",
            star = "ਜਨਮ ਨਕਸ਼ਤਰ",
            rasi = "ਚੰਦਰ ਰਾਸ਼ੀ",
            pickStar = "ਰਾਸ਼ੀ ਚੁਣਨ ਲਈ ਪਹਿਲਾਂ ਜਨਮ ਨਕਸ਼ਤਰ ਚੁਣੋ।",
            skipped = "ਜਨਮ ਵੇਰਵਿਆਂ ਤੋਂ ਬਿਨਾਂ ਜਾਂਚ ਨਹੀਂ ਹੋਈ: ਮੰਗਲ ਦੋਸ਼ ਅਤੇ ਪੂਰਾ ਗੁਣ ਮਿਲਾਨ (36 ਅੰਕ)। ਇਨ੍ਹਾਂ ਨੂੰ ਵੇਖਣ ਲਈ ਦੋਵਾਂ ਦੀ ਜਨਮ ਤਾਰੀਖ਼, ਸਮਾਂ ਅਤੇ ਥਾਂ ਭਰੋ।",
        ),
        Language.ODIA to StarMatchStrings(
            chip = "କେବଳ ନକ୍ଷତ୍ର ଓ ରାଶି",
            star = "ଜନ୍ମ ନକ୍ଷତ୍ର",
            rasi = "ଚନ୍ଦ୍ର ରାଶି",
            pickStar = "ରାଶି ବାଛିବାକୁ ପ୍ରଥମେ ଜନ୍ମ ନକ୍ଷତ୍ର ବାଛନ୍ତୁ।",
            skipped = "ଜନ୍ମ ବିବରଣୀ ବିନା ଯାଞ୍ଚ ହୋଇନାହିଁ: ମଙ୍ଗଳ ଦୋଷ ଓ ପୂରା ଗୁଣ ମିଳନ (36 ଅଙ୍କ)। ସେଗୁଡ଼ିକ ଦେଖିବାକୁ ଦୁହିଁଙ୍କ ଜନ୍ମ ତାରିଖ, ସମୟ ଓ ସ୍ଥାନ ଦିଅନ୍ତୁ।",
        ),
    ),
)
