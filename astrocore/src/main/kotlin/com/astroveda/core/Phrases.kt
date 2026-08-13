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

    // -- Multi-section readings (English defaults; other packs inherit until
    //    translated). All defaulted so the 10 non-English packs keep compiling. -

    // Section headings — one per block the interpreter can emit.
    val hdgOverview: String = "Overview",
    val hdgInnerNature: String = "Heart & Mind",
    val hdgBirthStar: String = "Your Birth Star",
    val hdgYogas: String = "Special Combinations",
    val hdgStrengths: String = "Your Strengths",
    val hdgChallenges: String = "Challenges & Growth",
    val hdgTiming: String = "Timing & Periods",
    val hdgGuidance: String = "Guidance",
    val hdgWork: String = "Work & Ambition",
    val hdgHeart: String = "Matters of the Heart",
    val hdgPartner: String = "Partnership & Timing",
    val hdgMoney: String = "Money & Finances",
    val hdgVitality: String = "Body & Vitality",
    val hdgCareArea: String = "Areas to Care For",
    val hdgHome: String = "Home & Roots",
    val hdgLearning: String = "Mind & Learning",
    val hdgRemedy: String = "Supportive Practices",
    val hdgPlacement: String = "The Placement",
    val hdgOutlook: String = "The Road Ahead",

    // Strengths detector
    val dignityWordExalted: String = "exalted",
    val dignityWordOwn: String = "in its own sign",
    val strengthExalted: String =
        "{planet} is powerfully placed ({word}) in your {ord} house — a real strength you can lean on, giving {sig} an easy, natural expression.",
    val strengthOwnSign: String =
        "{planet} sits in its own sign in your {ord} house, comfortable and self-assured — {sig} come to you with less friction than for most.",
    val strengthBenefic: String =
        "Natural benefics cast a supportive, protective influence over this area — it tends to hold up and to recover well from setbacks.",
    val strengthNone: String =
        "Your steadiest strengths here are built rather than inherited — consistency is your real advantage, and it compounds over the years.",

    // Challenges detector
    val challengesIntro: String =
        "Every chart carries a few areas that ask for conscious effort. Naming them isn't a warning — it's where your fastest growth is hidden.",
    val challengeDebil: String =
        "{planet} ({sig}) sits in its sign of debilitation in your {ord} house, so this energy can feel blocked or unsure early on. Worked with patiently, it often becomes a place of hard-won mastery.",
    val challengeDusthana: String =
        "{planet} ({sig}) sits in your {ord} house of {area} — one of the chart's more demanding placements. It asks you to face this area honestly rather than avoid it, and rewards you with resilience.",
    val challengeMalefic: String =
        "A testing aspect (drishti) from {names} falls across this part of life, so progress here is rarely handed to you — but what you build tends to last.",
    val challengeNone: String =
        "No major affliction stands out in this area. Your main task is simply not to take the ease for granted, and to keep applying yourself.",

    // Birth star (nakshatra)
    val birthStar: String =
        "You were born under {nak} nakshatra (pada {pada}), ruled by {lord}. {trait}",
    val birthStarMoon: String =
        "Your Moon rests in {nak} nakshatra — your deepest emotional signature: {trait}",
    /** Localized nakshatra display name, keyed by the engine's Sanskrit name.
     *  English default is empty — the interpreter falls back to the raw name. */
    val nakshatraName: Map<String, String> = emptyMap(),
    /** One-line trait per nakshatra (English). Keyed by the Sanskrit name. */
    val nakshatraTrait: Map<String, String> = mapOf(
        "Ashwini" to "Quick, pioneering and energetic — you like to start things and to heal or help others.",
        "Bharani" to "Intense, disciplined and creative — you carry things through even when they demand real endurance.",
        "Krittika" to "Sharp, determined and purifying — you cut through confusion and hold high standards.",
        "Rohini" to "Magnetic, artistic and grounded — you draw comfort, beauty and abundance towards you.",
        "Mrigashira" to "Curious, gentle and searching — a seeker who is always exploring and refining.",
        "Ardra" to "Deep, transformative and perceptive — you feel storms and clear the air, growing through change.",
        "Punarvasu" to "Optimistic, wise and resilient — you return, renew and find your way home again.",
        "Pushya" to "Nourishing, steady and dutiful — one of the most supportive, protective stars to be born under.",
        "Ashlesha" to "Insightful, hypnotic and shrewd — you read people deeply and understand hidden currents.",
        "Magha" to "Regal, proud and honouring of tradition — you carry ancestry and a natural sense of authority.",
        "Purva Phalguni" to "Warm, creative and pleasure-loving — you value love, rest, generosity and the good life.",
        "Uttara Phalguni" to "Reliable, generous and organised — a dependable friend and a builder of lasting bonds.",
        "Hasta" to "Skilful, clever and hands-on — you make things work, with craft, wit and dexterity.",
        "Chitra" to "Brilliant, stylish and design-minded — you create beauty and want your work to shine.",
        "Swati" to "Independent, adaptable and diplomatic — you value freedom, balance and self-made success.",
        "Vishakha" to "Goal-driven, ambitious and focused — you pursue what you want with patient determination.",
        "Anuradha" to "Devoted, friendly and cooperative — you build success through loyalty and genuine connection.",
        "Jyeshtha" to "Protective, capable and strong-willed — a natural leader who shoulders responsibility.",
        "Mula" to "Investigative, unshakeable and root-seeking — you dig to the truth and rebuild from the ground.",
        "Purva Ashadha" to "Invincible in spirit, persuasive and proud — you inspire others and rarely give up.",
        "Uttara Ashadha" to "Principled, enduring and honourable — you win through integrity and lasting effort.",
        "Shravana" to "Attentive, learned and connective — you listen, learn and link people and knowledge.",
        "Dhanishta" to "Rhythmic, wealthy in spirit and adaptable — you thrive with music, movement and drive.",
        "Shatabhisha" to "Independent, healing and mysterious — a private thinker drawn to truth and remedy.",
        "Purva Bhadrapada" to "Idealistic, intense and visionary — you burn for meaning and a higher purpose.",
        "Uttara Bhadrapada" to "Wise, calm and deep — a steady, compassionate soul with great inner reserves.",
        "Revati" to "Kind, imaginative and nurturing — a gentle guide who wishes the whole world well.",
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
