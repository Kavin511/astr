package com.astroveda.core

/**
 * Traditional planet correspondences used for lucky elements: Chaldean
 * numerology numbers, weekday rulership, planetary colours and the
 * Chaldean hora sequence. Planets are named as in [Chart.planets] ("Sun" …
 * "Ketu"); weekdays are 0 = Sunday … 6 = Saturday.
 */
object LuckyRules {

    val PLANETS = listOf("Sun", "Moon", "Mars", "Mercury", "Jupiter", "Venus", "Saturn", "Rahu", "Ketu")

    val COLOUR_KEYS = listOf("orange", "white", "red", "green", "yellow", "pink", "dark_blue", "grey", "brown")

    /** Hora lords in Chaldean order (slowest to fastest); each hora passes to the next. */
    val HORA_ORDER = listOf("Saturn", "Jupiter", "Mars", "Sun", "Venus", "Mercury", "Moon")

    private val VARA_LORDS = listOf("Sun", "Moon", "Mars", "Mercury", "Jupiter", "Venus", "Saturn")

    private val NUMBER = mapOf(
        "Sun" to 1, "Moon" to 2, "Jupiter" to 3, "Rahu" to 4, "Mercury" to 5,
        "Venus" to 6, "Ketu" to 7, "Saturn" to 8, "Mars" to 9,
    )

    private val WEEKDAY = mapOf(
        "Sun" to 0, "Moon" to 1, "Mars" to 2, "Mercury" to 3, "Jupiter" to 4,
        "Venus" to 5, "Saturn" to 6, "Rahu" to 6, "Ketu" to 2,
    )

    private val COLOUR = mapOf(
        "Sun" to "orange", "Moon" to "white", "Mars" to "red", "Mercury" to "green",
        "Jupiter" to "yellow", "Venus" to "pink", "Saturn" to "dark_blue",
        "Rahu" to "grey", "Ketu" to "brown",
    )

    private val ARGB = mapOf(
        "orange" to 0xFFF57C00, "white" to 0xFFFFFFFF, "red" to 0xFFD32F2F,
        "green" to 0xFF388E3C, "yellow" to 0xFFFBC02D, "pink" to 0xFFEC407A,
        "dark_blue" to 0xFF1A237E, "grey" to 0xFF757575, "brown" to 0xFF6D4C41,
    )

    private val COLOUR_NAMES: Map<String, List<String>> = mapOf(
        "en" to listOf("Orange", "White", "Red", "Green", "Yellow", "Pink", "Dark blue", "Grey", "Brown"),
        "hi" to listOf("नारंगी", "सफ़ेद", "लाल", "हरा", "पीला", "गुलाबी", "गहरा नीला", "स्लेटी", "भूरा"),
        "bn" to listOf("কমলা", "সাদা", "লাল", "সবুজ", "হলুদ", "গোলাপি", "গাঢ় নীল", "ধূসর", "বাদামি"),
        "te" to listOf("నారింజ రంగు", "తెలుపు", "ఎరుపు", "ఆకుపచ్చ", "పసుపు", "గులాబీ రంగు", "ముదురు నీలం", "బూడిద రంగు", "గోధుమ రంగు"),
        "mr" to listOf("नारिंगी", "पांढरा", "लाल", "हिरवा", "पिवळा", "गुलाबी", "गडद निळा", "राखाडी", "तपकिरी"),
        "ta" to listOf("ஆரஞ்சு", "வெள்ளை", "சிவப்பு", "பச்சை", "மஞ்சள்", "இளஞ்சிவப்பு", "அடர் நீலம்", "சாம்பல்", "பழுப்பு"),
        "gu" to listOf("નારંગી", "સફેદ", "લાલ", "લીલો", "પીળો", "ગુલાબી", "ઘેરો વાદળી", "રાખોડી", "કથ્થાઈ"),
        "kn" to listOf("ಕಿತ್ತಳೆ ಬಣ್ಣ", "ಬಿಳಿ", "ಕೆಂಪು", "ಹಸಿರು", "ಹಳದಿ", "ಗುಲಾಬಿ ಬಣ್ಣ", "ಗಾಢ ನೀಲಿ", "ಬೂದು ಬಣ್ಣ", "ಕಂದು ಬಣ್ಣ"),
        "ml" to listOf("ഓറഞ്ച്", "വെള്ള", "ചുവപ്പ്", "പച്ച", "മഞ്ഞ", "പിങ്ക്", "കടുംനീല", "ചാരനിറം", "തവിട്ട്"),
        "pa" to listOf("ਸੰਤਰੀ", "ਚਿੱਟਾ", "ਲਾਲ", "ਹਰਾ", "ਪੀਲਾ", "ਗੁਲਾਬੀ", "ਗੂੜ੍ਹਾ ਨੀਲਾ", "ਸਲੇਟੀ", "ਭੂਰਾ"),
        "or" to listOf("କମଳା", "ଧଳା", "ନାଲି", "ସବୁଜ", "ହଳଦିଆ", "ଗୋଲାପୀ", "ଗାଢ଼ ନୀଳ", "ଧୂସର", "ମାଟିଆ"),
    )

    /** Chaldean numerology number (1..9) ruled by [planet]. */
    fun number(planet: String): Int = NUMBER.getValue(planet)

    /** Weekday ruled by [planet] (Rahu shares Saturday, Ketu shares Tuesday). */
    fun weekday(planet: String): Int = WEEKDAY.getValue(planet)

    /** Colour key ([COLOUR_KEYS]) of [planet]. */
    fun colourKey(planet: String): String = COLOUR.getValue(planet)

    /** Natal lucky colour, number and weekday: those of the lagna lord. */
    fun natal(chart: Chart): Lucky {
        val lord = ChartInsights.signLord(chart.ascendant.signIndex)
        return Lucky(colourKey(lord), number(lord), weekday(lord))
    }

    /** Lord of the weekday (vara) [weekday]. */
    fun varaLord(weekday: Int): String = VARA_LORDS[Math.floorMod(weekday, 7)]

    /**
     * Lord of the [horaIndex]-th hora counted from sunrise (0..11 by day,
     * 12..23 by night) on [weekday]. The first hora belongs to the vara lord.
     */
    fun horaLord(weekday: Int, horaIndex: Int): String {
        require(horaIndex >= 0) { "horaIndex must be >= 0: $horaIndex" }
        val start = HORA_ORDER.indexOf(varaLord(weekday))
        return HORA_ORDER[(start + horaIndex) % HORA_ORDER.size]
    }

    /** Display name of [colourKey] in [langCode]; unknown languages fall back to English. */
    fun colourName(colourKey: String, langCode: String): String {
        val i = COLOUR_KEYS.indexOf(colourKey)
        require(i >= 0) { "Unknown colour key: $colourKey" }
        val names = COLOUR_NAMES[langCode.lowercase()] ?: COLOUR_NAMES.getValue("en")
        return names[i]
    }

    /** Swatch colour of [colourKey] as 0xAARRGGBB. */
    fun colourArgb(colourKey: String): Long = ARGB.getValue(colourKey)
}
