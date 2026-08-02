package com.astroveda.core

/**
 * Localizable phrase pack for the deterministic [VedicInterpreter].
 *
 * Every user-facing string the engine can emit lives here as either a fragment
 * (sign trait, house area, planet significations…) or a template with `{named}`
 * placeholders. The engine composes readings purely from the active pack, so a
 * reading is produced natively in the chosen language — still fully deterministic
 * (same chart + language -> same text), no AI, offline.
 *
 * Houses are always 1..12, so ordinals are just a 12-element list per language
 * (avoids ordinal grammar rules). Add a language by writing another [Phrases]
 * instance and registering it in [phrasesFor].
 */
data class Phrases(
    // -- Fragment tables ------------------------------------------------------
    val signTrait: List<String>,      // 12, indexed by signIndex
    val signName: List<String>,       // 12, native sign names
    val ordHouse: List<String>,       // 12, "1st".."12th" (native)
    val transitHouse: List<String>,   // 12, indexed by (house-1): transit-through-house phrase
    val planetName: Map<String, String>,   // English key -> localized planet name
    val planetSig: Map<String, String>,    // planet -> significations phrase
    val houseArea: Map<Int, String>,       // 1..12 -> life area phrase
    val dashaTheme: Map<String, String>,   // planet -> dasha life-theme phrase
    val remedy: Map<String, String>,       // planet -> gentle remedy suggestion

    // -- Dignity / status clauses --------------------------------------------
    val dignityExalted: String,
    val dignityDebil: String,
    val dignityOwn: String,
    val retro: String,

    // -- Yogas & richer clauses (English defaults; other packs inherit until
    //    translated — see phrasesFor). Keep additions defaulted so the 10
    //    non-English packs keep compiling untouched. --------------------------
    /** Debilitated but cancelled (Neecha Bhanga) — softer than [dignityDebil]. */
    val dignityDebilCancelled: String =
        ", debilitated yet with a classical cancellation (Neecha Bhanga) — early struggle in this area tends to convert into an unexpected rise",
    /** Appended when two or more planets share the governing house. */
    val occupantsBlend: String =
        " Sharing one house, their energies blend and amplify each other here.",
    /** Lead-in line for the yoga summary. */
    val yogaIntro: String = "A few special combinations (yogas) stand out in your chart:",
    /** Per-yoga bullet template: {name} and {desc}. */
    val yogaLine: String = "• {name}: {desc}",
    /** Benefic drishti onto the topic house: {names}. */
    val aspectBenefic: String =
        "The gaze (drishti) of {names} falls on this area — a supportive, steadying influence.",
    /** Malefic drishti onto the topic house: {names}. */
    val aspectMalefic: String =
        "This area also receives a testing aspect (drishti) from {names}, which asks for care and rewards patience.",
    /** Peak antardasha sub-window within a supportive maha: {lord}{y1}{y2}{topicWord}. */
    val timingPeak: String =
        "The peak stretch for {topicWord} is the {lord} sub-period within it, roughly {y1}–{y2}.",
    /** Yoga display names, keyed by [Yogas] keys. */
    val yogaName: Map<String, String> = mapOf(
        "ruchaka" to "Ruchaka Yoga", "bhadra" to "Bhadra Yoga", "hamsa" to "Hamsa Yoga",
        "malavya" to "Malavya Yoga", "sasa" to "Sasa Yoga",
        "budhaAditya" to "Budha-Aditya Yoga", "gajaKesari" to "Gaja Kesari Yoga",
        "chandraMangala" to "Chandra-Mangala Yoga", "neechaBhanga" to "Neecha Bhanga Raja Yoga",
        "kemadruma" to "Kemadruma", "kemadrumaCancelled" to "Kemadruma (cancelled)",
    ),
    /** One-line meaning for each yoga, keyed by [Yogas] keys. */
    val yogaDesc: Map<String, String> = mapOf(
        "ruchaka" to "Mars strong in an angle gives courage, leadership and a commanding presence.",
        "bhadra" to "Mercury strong in an angle sharpens intellect, speech and a head for business.",
        "hamsa" to "Jupiter strong in an angle brings wisdom, principles and the respect of others.",
        "malavya" to "Venus strong in an angle grants charm, comfort and artistic grace.",
        "sasa" to "Saturn strong in an angle builds authority, endurance and a rise earned through effort.",
        "budhaAditya" to "Sun and Mercury together brighten intelligence, clarity and self-expression.",
        "gajaKesari" to "Jupiter angular to the Moon lends sound judgement, good name and steady fortune.",
        "chandraMangala" to "Moon with Mars drives ambition, earning power and emotional intensity.",
        "neechaBhanga" to "a debilitated planet's weakness is cancelled, turning early struggle into later rise.",
        "kemadruma" to "the Moon stands unsupported by its neighbours, which can bring spells of feeling alone; routine and reaching out help greatly.",
        "kemadrumaCancelled" to "the Moon's isolation is offset by supporting planets — steadiness and support tend to arrive when most needed.",
    ),

    // -- Leads ----------------------------------------------------------------
    val leadYour: String,          // "Your"
    val leadChartRuler: String,    // "Your chart ruler"
    val agePartYou: String,        // "you" (used in dasha when age unknown)
    val agePartAtAge: String,      // "At {age}, you"

    // -- Shared sentence templates -------------------------------------------
    val houseGoverns: String,      // {label}{ord}{area}{sign}{trait}
    val lordSameHouse: String,     // {lord}{dignity}
    val lordOtherHouse: String,    // {lord}{ord}{area}{dignity}
    val occupants: String,         // {names}{sig}
    val planetSits: String,        // {lead}{planet}{sig}{ord}{area}{sign}{dignity}{retro}
    val timingNow: String,         // {lord}{topicWord}{year}
    val timingNext: String,        // {topicWord}{lord}{y1}{y2}
    val timingAntar: String,       // {lord}{ym}{topicWord}
    // topic-words fed into the timing templates
    val topicCareer: String, val topicRomance: String, val topicMarriage: String,
    val topicFinance: String, val topicStudy: String, val topicFamily: String,

    // -- Age milestones -------------------------------------------------------
    val saturnReturn1: String,
    val saturnReturn2: String,
    val jupiterReturn: String,

    // -- Topic: titles --------------------------------------------------------
    val titlePersonality: String, val titleCareer: String, val titleLove: String,
    val titleMarriage: String, val titleWealth: String, val titleHealth: String,
    val titleFamily: String, val titleEducation: String, val titleRemedies: String,
    val titleDasha: String, val titleMangal: String, val titleSadeSati: String,

    // -- Topic: labels (governing-house labels) ------------------------------
    val labelCareer: String, val labelLove5: String, val labelMarriage7: String,
    val labelWealth2: String, val labelWealth11: String, val labelHealth1: String,
    val labelHealth6: String, val labelFamily4: String, val labelFamily2: String,
    val labelEdu5: String,

    // -- Personality ----------------------------------------------------------
    val persAsc: String, val persRulerSuffix: String, val persMoon: String,
    val persSun: String, val persClose: String,

    // -- Career ---------------------------------------------------------------
    val careerSaturnSuffix: String, val careerAgeYoung: String, val careerAgeEstablish: String,
    val careerAgePeak: String, val careerAgeElder: String, val careerClose: String,

    // -- Love -----------------------------------------------------------------
    val loveVenusSuffix: String, val loveMoon: String, val loveClose: String,

    // -- Marriage -------------------------------------------------------------
    val marriageVenusSuffix: String, val marriageMangal: String,
    val marriageAgeYoung: String, val marriageAgeWindow: String,
    val marriageAgeDepth: String, val marriageAgeCompanion: String, val marriageClose: String,

    // -- Wealth ---------------------------------------------------------------
    val wealthJupiterSuffix: String, val wealthAgeYoung: String, val wealthAgePrime: String,
    val wealthAgePreserve: String, val wealthClose: String,

    // -- Health ---------------------------------------------------------------
    val healthLordSuffix: String, val healthAgeYoung: String, val healthAgeMid: String,
    val healthAgeElder: String, val healthClose: String,

    // -- Family ---------------------------------------------------------------
    val familyMoonSuffix: String, val familyClose: String,

    // -- Education ------------------------------------------------------------
    val eduMercurySuffix: String, val eduJupiterSuffix: String, val eduAgeYoung: String,
    val eduAgeMid: String, val eduAgeElder: String, val eduClose: String,

    // -- Remedies -------------------------------------------------------------
    val remIntro: String, val remWeak: String, val remDasha: String, val remClose: String,

    // -- Dasha ----------------------------------------------------------------
    val dashaCurrent: String, val dashaAntar: String, val dashaLordHouse: String,
    val dashaNext: String, val dashaClose: String,

    // -- Mangal Dosha ---------------------------------------------------------
    val mdIntro: String, val mdPresent1: String, val mdPresent2: String,
    val mdAbsent1: String, val mdAbsent2: String,

    // -- Sade Sati ------------------------------------------------------------
    val ssIntro: String, val ssMoon: String, val ssRising: String, val ssPeak: String,
    val ssSetting: String, val ssOutside: String, val ssTransit: String,
    val ssNoTransit: String, val ssClose: String,

    // -- Horoscope ------------------------------------------------------------
    val periodDay: String, val periodWeek: String, val periodMonth: String, val periodYear: String,
    val periodDayWord: String, val periodWeekWord: String, val periodMonthWord: String, val periodYearWord: String,
    val horoDriver: String, val horoNoTransit: String, val horoDasha: String,
    val horoClose: String, val horoFallback: String,
)

/** Substitute `{key}` placeholders in a template string. */
internal fun String.fmt(vararg pairs: Pair<String, String>): String {
    var s = this
    for ((k, v) in pairs) s = s.replace("{$k}", v)
    return s
}

/** Resolve the phrase pack for a language code ("en","hi","bn",…). Falls back to English. */
fun phrasesFor(lang: String): Phrases = when (lang.lowercase()) {
    "hi" -> HI_PHRASES
    "bn" -> BN_PHRASES
    "te" -> TE_PHRASES
    "mr" -> MR_PHRASES
    "ta" -> TA_PHRASES
    "kn" -> KN_PHRASES
    "pa" -> PA_PHRASES
    "gu" -> GU_PHRASES
    "ml" -> ML_PHRASES
    "or" -> OR_PHRASES
    else -> EN_PHRASES
}
