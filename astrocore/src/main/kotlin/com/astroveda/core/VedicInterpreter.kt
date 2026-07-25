package com.astroveda.core

import java.time.Instant

/**
 * Deterministic, rule-based Vedic interpretation engine.
 *
 * Given the same [Chart] this always produces the same reading — no AI, no
 * network, no per-reading cost. Interpretations are composed from classical
 * Jyotish building blocks: the governing house for a topic, its rashi and lord,
 * the lord's placement and dignity, occupying planets, and the running
 * Vimshottari dasha. This is the "source of truth" for predictions; any prose
 * layer on top only rephrases what this engine decides.
 *
 * Pure Kotlin, JVM-testable. Time-dependent topics (dasha, and — when a
 * [TransitContext] is supplied — sade sati and the horoscopes) read the current
 * instant; everything else depends only on the natal chart.
 */
object VedicInterpreter {

    /** A finished reading: a heading plus a few plain-language paragraphs. */
    data class Reading(val title: String, val paragraphs: List<String>) {
        /** Flattened text (blank line between paragraphs) for display / TTS. */
        fun text(): String = paragraphs.joinToString("\n\n")
    }

    /**
     * Current transit sign indices (0..11) for the slow/relevant grahas, used by
     * the transit-sensitive topics. Supplied by the app layer (which owns the
     * ephemeris); optional so natal topics need nothing.
     */
    data class TransitContext(
        val saturnSignIndex: Int,
        val jupiterSignIndex: Int,
        val sunSignIndex: Int,
        val moonSignIndex: Int,
    )

    fun interpret(chart: Chart, topic: String, transit: TransitContext? = null): Reading {
        val key = topic.lowercase().trim()
        return when {
            key.startsWith("personality") -> personality(chart)
            key.startsWith("career")      -> career(chart)
            key.startsWith("love")        -> love(chart)
            key.startsWith("marriage")    -> marriage(chart)
            key.startsWith("wealth")      -> wealth(chart)
            key.startsWith("health")      -> health(chart)
            key.startsWith("family")      -> family(chart)
            key.startsWith("education")   -> education(chart)
            key.startsWith("remedies")    -> remedies(chart)
            key.startsWith("dasha")       -> dasha(chart)
            key.startsWith("mangal")      -> mangalDosha(chart)
            key.startsWith("sade")        -> sadeSati(chart, transit)
            key.startsWith("today")       -> horoscope(chart, transit, Period.DAY)
            key.startsWith("week")        -> horoscope(chart, transit, Period.WEEK)
            key.startsWith("month")       -> horoscope(chart, transit, Period.MONTH)
            key.startsWith("year")        -> horoscope(chart, transit, Period.YEAR)
            else                          -> personality(chart)
        }
    }

    // =========================================================================
    // Knowledge base
    // =========================================================================

    private val SIGN_TRAIT = listOf(
        "bold, energetic and quick to act",
        "steady, patient and grounded",
        "curious, communicative and adaptable",
        "sensitive, nurturing and intuitive",
        "confident, warm and expressive",
        "practical, precise and analytical",
        "balanced, charming and fair-minded",
        "intense, determined and perceptive",
        "optimistic, philosophical and freedom-loving",
        "disciplined, ambitious and responsible",
        "independent, original and humane",
        "compassionate, imaginative and gentle",
    )

    // Life area governed by each house (1..12).
    private val HOUSE_AREA = mapOf(
        1 to "your self, body and outlook",
        2 to "wealth, speech and family",
        3 to "courage, siblings and initiative",
        4 to "home, mother and inner peace",
        5 to "creativity, romance and children",
        6 to "work, health and daily effort",
        7 to "partnership and marriage",
        8 to "change, depth and shared resources",
        9 to "fortune, beliefs and higher learning",
        10 to "career and public standing",
        11 to "gains, friendships and aspirations",
        12 to "rest, letting go and spirituality",
    )

    private val PLANET_SIG = mapOf(
        "Sun" to "identity, confidence and vitality",
        "Moon" to "emotions, mind and sense of comfort",
        "Mars" to "drive, courage and energy",
        "Mercury" to "intellect, communication and skill",
        "Jupiter" to "wisdom, growth and good fortune",
        "Venus" to "love, beauty and relationships",
        "Saturn" to "discipline, patience and responsibility",
        "Rahu" to "ambition, desire and unconventional paths",
        "Ketu" to "detachment, intuition and spirituality",
    )

    private val DASHA_THEME = mapOf(
        "Sun" to "stepping into authority, recognition and self-confidence",
        "Moon" to "emotional life, home, and connection with people",
        "Mars" to "action, courage and pushing projects forward",
        "Mercury" to "learning, communication, business and skill-building",
        "Jupiter" to "growth, wisdom, opportunity and good fortune",
        "Venus" to "relationships, comfort, creativity and material ease",
        "Saturn" to "discipline, hard work and slow but lasting progress",
        "Rahu" to "ambition, big desires and unconventional gains",
        "Ketu" to "letting go, inner growth and spiritual turning points",
    )

    // Exaltation sign index per planet; debilitation is the opposite sign.
    private val EXALTATION = mapOf(
        "Sun" to 0, "Moon" to 1, "Mars" to 9, "Mercury" to 5,
        "Jupiter" to 3, "Venus" to 11, "Saturn" to 6,
    )

    // Simple, respectful, non-medical remedy suggestion per planet.
    private val REMEDY = mapOf(
        "Sun" to "greet the sunrise, and honour your father figures",
        "Moon" to "keep a calm evening routine and stay close to water and family",
        "Mars" to "channel restlessness into exercise, and act with patience not haste",
        "Mercury" to "read, write, and keep your word carefully",
        "Jupiter" to "study something meaningful and give a little to those who teach or guide",
        "Venus" to "make time for beauty, art and kindness in relationships",
        "Saturn" to "serve the elderly and the hard-working, and stay consistent",
        "Rahu" to "avoid shortcuts, keep clear boundaries, and ground yourself daily",
        "Ketu" to "make room for quiet, meditation and simple living",
    )

    // =========================================================================
    // Small helpers
    // =========================================================================

    private fun ord(n: Int): String = when (n) {
        1 -> "1st"; 2 -> "2nd"; 3 -> "3rd"; 21 -> "21st"; 22 -> "22nd"; 23 -> "23rd"
        else -> "${n}th"
    }

    private fun placement(chart: Chart, name: String): Placement? =
        chart.planets.firstOrNull { it.name == name }

    private fun area(house: Int): String = HOUSE_AREA[house] ?: "this area of life"

    private fun sig(planet: String): String = PLANET_SIG[planet] ?: "its natural significations"

    /** Dignity clause for a planet in a sign, e.g. ", exalted and very strong here". */
    private fun dignityClause(planet: String, signIndex: Int): String {
        val exalt = EXALTATION[planet]
        val debil = exalt?.let { (it + 6) % 12 }
        val ownSign = runCatching { ChartInsights.signLord(signIndex) == planet }.getOrDefault(false)
        return when {
            exalt != null && signIndex == exalt -> ", exalted and very strong here"
            debil != null && signIndex == debil -> ", though here it must work harder to show its best"
            ownSign -> ", in its own sign — comfortable and strong"
            else -> ""
        }
    }

    /** "Your Venus (love, beauty and relationships) sits in the 7th house of partnership…, exalted…". */
    private fun planetSentence(chart: Chart, name: String, lead: String = "Your"): String {
        val p = placement(chart, name) ?: return "$name is not placed in this chart."
        val retro = if (p.retrograde) ", retrograde (its lessons turn inward)" else ""
        return "$lead $name (${sig(name)}) sits in the ${ord(p.house)} house of ${area(p.house)}, " +
            "in ${p.signEn}${dignityClause(name, p.signIndex)}$retro."
    }

    /** Governing-house sentence: sign trait + lord placement. */
    private fun houseSentence(chart: Chart, house: Int, label: String): String {
        val signIdx = ChartInsights.houseSign(chart, house)
        val sign = AstroConstants.SIGNS_EN[signIdx]
        val lord = ChartInsights.signLord(signIdx)
        val lordP = placement(chart, lord)
        val trait = SIGN_TRAIT[signIdx]
        val base = "$label is shaped by your ${ord(house)} house (${area(house)}), which falls in " +
            "$sign — a $trait influence."
        val lordPart = when {
            lordP == null -> ""
            lordP.house == house ->
                " Its ruler, $lord, sits in this very house${dignityClause(lord, lordP.signIndex)}, " +
                    "reinforcing this area strongly."
            else ->
                " Its ruler, $lord, sits in your ${ord(lordP.house)} house of " +
                    "${area(lordP.house)}${dignityClause(lord, lordP.signIndex)}, linking those " +
                    "matters closely to this part of your life."
        }
        return base + lordPart
    }

    private fun occupantsSentence(chart: Chart, house: Int): String? {
        val occ = ChartInsights.planetsInHouse(chart, house)
        if (occ.isEmpty()) return null
        val names = occ.joinToString(", ") { it.name }
        val first = occ.first().name
        return "With $names placed here, ${sig(first)} play a direct role — a defining feature of this area."
    }

    private fun currentDasha(chart: Chart): Pair<String?, String?> {
        val dasha = runCatching { VimshottariDasha.compute(chart, Instant.now()) }.getOrNull()
            ?: return null to null
        val maha = dasha.current?.maha?.lord
        val now = Instant.now()
        val antar = dasha.current?.antarDashas?.firstOrNull { a ->
            runCatching {
                val s = java.time.OffsetDateTime.parse(a.startDate).toInstant()
                val e = java.time.OffsetDateTime.parse(a.endDate).toInstant()
                !now.isBefore(s) && now.isBefore(e)
            }.getOrDefault(false)
        }?.lord
        return maha to antar
    }

    private fun dashaSentence(chart: Chart, topicWord: String): String? {
        val (maha, antar) = currentDasha(chart)
        if (maha == null) return null
        val theme = DASHA_THEME[maha] ?: "its own themes"
        val antarPart = if (antar != null && antar != maha) {
            " Within it, the $antar sub-period adds a flavour of ${DASHA_THEME[antar]?.substringBefore(',') ?: "its own"}."
        } else ""
        return "You are currently in your $maha Mahadasha — a chapter about $theme. " +
            "This shapes how $topicWord unfolds right now.$antarPart"
    }

    // =========================================================================
    // Topic readings
    // =========================================================================

    private fun personality(chart: Chart): Reading {
        val ascIdx = chart.ascendant.signIndex
        val asc = AstroConstants.SIGNS_EN[ascIdx]
        val ascLord = ChartInsights.signLord(ascIdx)
        val moon = placement(chart, "Moon")
        val sun = placement(chart, "Sun")
        val paras = mutableListOf<String>()

        paras += "With $asc rising, you meet the world in a ${SIGN_TRAIT[ascIdx]} way. " +
            "This is the first impression you give and the instinctive stance you take in life."
        paras += planetSentence(chart, ascLord, lead = "Your chart ruler") +
            " Where this planet sits shows where you most naturally put your energy."
        val moonLine = if (moon != null)
            "Emotionally, your Moon in ${moon.signEn} makes your inner world ${SIGN_TRAIT[moon.signIndex]}."
        else ""
        val sunLine = if (sun != null)
            " At your core, the Sun in ${sun.signEn} gives you a ${SIGN_TRAIT[sun.signIndex]} sense of self."
        else ""
        paras += (moonLine + sunLine).trim()
        occupantsSentence(chart, 1)?.let { paras += it }
        paras += "Your strength is to lean into these natural qualities while staying aware of their extremes."
        return Reading("Personality", paras.filter { it.isNotBlank() })
    }

    private fun career(chart: Chart): Reading {
        val paras = mutableListOf<String>()
        paras += houseSentence(chart, 10, "Your career and public life")
        occupantsSentence(chart, 10)?.let { paras += it }
        paras += planetSentence(chart, "Saturn").let {
            it.dropLast(1) + " — and Saturn shows the discipline and service through which your work matures."
        }
        paras += planetSentence(chart, "Sun").let {
            it.dropLast(1) + ", which reflects your appetite for recognition and leadership."
        }
        dashaSentence(chart, "your work life")?.let { paras += it }
        paras += "Progress favours patience and visible, trustworthy effort over shortcuts."
        return Reading("Career", paras)
    }

    private fun love(chart: Chart): Reading {
        val paras = mutableListOf<String>()
        paras += houseSentence(chart, 5, "Romance and affection")
        paras += planetSentence(chart, "Venus").let {
            it.dropLast(1) + ", which describes how you give and receive love."
        }
        occupantsSentence(chart, 5)?.let { paras += it }
        val moon = placement(chart, "Moon")
        if (moon != null) paras += "Your Moon in ${moon.signEn} means you feel safest with a partner who is ${SIGN_TRAIT[moon.signIndex]}."
        dashaSentence(chart, "your romantic life")?.let { paras += it }
        paras += "You flourish in love when you feel both understood and free to be yourself."
        return Reading("Love", paras)
    }

    private fun marriage(chart: Chart): Reading {
        val paras = mutableListOf<String>()
        paras += houseSentence(chart, 7, "Marriage and partnership")
        occupantsSentence(chart, 7)?.let { paras += it }
        paras += planetSentence(chart, "Venus").let { it.dropLast(1) + " — a key indicator of harmony with a partner." }
        paras += planetSentence(chart, "Jupiter").let { it.dropLast(1) + ", which brings blessing and steadiness to commitments." }
        val mars = placement(chart, "Mars")
        if (mars != null && mars.house in setOf(1, 2, 4, 7, 8, 12)) {
            paras += "Mars sits in the ${ord(mars.house)} house, a classical Mangal Dosha placement. " +
                "Traditionally this asks for patience and a well-matched partner; it is often softened by other placements, so treat it as a note of care, not a verdict."
        }
        dashaSentence(chart, "partnership matters")?.let { paras += it }
        paras += "Commitments made thoughtfully — rather than under pressure — tend to serve you best."
        return Reading("Marriage", paras)
    }

    private fun wealth(chart: Chart): Reading {
        val paras = mutableListOf<String>()
        paras += houseSentence(chart, 2, "Your wealth and savings")
        paras += houseSentence(chart, 11, "Your income and gains")
        occupantsSentence(chart, 11)?.let { paras += it }
        paras += planetSentence(chart, "Jupiter").let { it.dropLast(1) + ", the great planet of abundance." }
        dashaSentence(chart, "your finances")?.let { paras += it }
        paras += "Wealth tends to build steadily through discipline and honest effort rather than speculation."
        return Reading("Wealth", paras)
    }

    private fun health(chart: Chart): Reading {
        val paras = mutableListOf<String>()
        paras += houseSentence(chart, 1, "Your vitality and constitution")
        val ascLord = ChartInsights.houseLord(chart, 1)
        paras += planetSentence(chart, ascLord).let { it.dropLast(1) + " — the ruler of your body and overall stamina." }
        paras += houseSentence(chart, 6, "Your daily health and resilience")
        dashaSentence(chart, "your wellbeing")?.let { paras += it }
        paras += "Your vitality responds well to rhythm — regular rest, movement and meals. This is general guidance, not medical advice."
        return Reading("Health", paras)
    }

    private fun family(chart: Chart): Reading {
        val paras = mutableListOf<String>()
        paras += houseSentence(chart, 4, "Home, roots and your mother")
        paras += houseSentence(chart, 2, "Your immediate family and support")
        occupantsSentence(chart, 4)?.let { paras += it }
        paras += planetSentence(chart, "Moon").let { it.dropLast(1) + ", which governs nurture and belonging." }
        dashaSentence(chart, "home and family life")?.let { paras += it }
        paras += "Bonds deepen when you show up consistently rather than grandly."
        return Reading("Family", paras)
    }

    private fun education(chart: Chart): Reading {
        val paras = mutableListOf<String>()
        paras += houseSentence(chart, 4, "Your foundational learning")
        paras += houseSentence(chart, 5, "Your intelligence and creativity")
        paras += planetSentence(chart, "Mercury").let { it.dropLast(1) + ", which shapes how you think and study." }
        paras += planetSentence(chart, "Jupiter").let { it.dropLast(1) + ", the planet of wisdom and higher learning." }
        dashaSentence(chart, "study and growth")?.let { paras += it }
        paras += "You learn best when curiosity leads and study is steady rather than crammed."
        return Reading("Education", paras)
    }

    private fun remedies(chart: Chart): Reading {
        val paras = mutableListOf<String>()
        // Find the planet most in need of support: debilitated, else in a dusthana (6/8/12).
        val candidates = chart.planets.filter { it.name in EXALTATION.keys || it.name in setOf("Rahu", "Ketu") }
        val weak = candidates.firstOrNull { p ->
            val debil = EXALTATION[p.name]?.let { (it + 6) % 12 }
            p.signIndex == debil
        } ?: candidates.firstOrNull { it.house in setOf(6, 8, 12) }

        paras += "In Vedic tradition, remedies are gentle practices that help you work with your chart — not superstitions or guarantees. Here are simple, grounded suggestions for you."
        if (weak != null) {
            val rem = REMEDY[weak.name] ?: "keep a steady, sincere daily routine"
            paras += "${weak.name} (${sig(weak.name)}) is the placement that most benefits from care in your chart. A helpful practice: $rem."
        }
        val (maha, _) = currentDasha(chart)
        if (maha != null) {
            val rem = REMEDY[maha] ?: "stay consistent and patient"
            paras += "You are in your $maha period, so its qualities are especially active. During this chapter it helps to $rem."
        }
        paras += "Above all: a few quiet minutes each morning, honest effort, and small acts of generosity steady almost any planetary energy."
        return Reading("Remedies", paras)
    }

    private fun dasha(chart: Chart): Reading {
        val paras = mutableListOf<String>()
        val d = runCatching { VimshottariDasha.compute(chart, Instant.now()) }.getOrNull()
        if (d?.current == null) {
            return Reading("Dasha Period", listOf("Your dasha timeline could not be calculated for this chart."))
        }
        val maha = d.current!!.maha
        val theme = DASHA_THEME[maha.lord] ?: "its own themes"
        paras += "You are currently in your ${maha.lord} Mahadasha, running from ${maha.startDate.take(10)} to ${maha.endDate.take(10)}. " +
            "This is a life chapter centred on $theme."
        val (_, antar) = currentDasha(chart)
        if (antar != null) {
            paras += "Within it, the $antar sub-period (antardasha) is active now, adding a layer of ${DASHA_THEME[antar]?.substringBefore(',') ?: "its own qualities"}."
        }
        // Where the maha lord sits colours the whole period.
        placement(chart, maha.lord)?.let {
            paras += "Because your ${maha.lord} sits in the ${ord(it.house)} house of ${area(it.house)}, this period especially touches that part of your life."
        }
        paras += "Use this chapter with its grain rather than against it — that is where the ease is."
        return Reading("Dasha Period", paras)
    }

    private fun mangalDosha(chart: Chart): Reading {
        val mars = placement(chart, "Mars")
            ?: return Reading("Mangal Dosha", listOf("Mars is not placed in this chart, so Mangal Dosha cannot be assessed."))
        val doshaHouses = setOf(1, 2, 4, 7, 8, 12)
        val present = mars.house in doshaHouses
        val paras = mutableListOf<String>()
        paras += "Mangal Dosha (also called Manglik) is a classical check on the placement of Mars, since Mars carries strong, assertive energy that can affect relationships if unbalanced."
        if (present) {
            paras += "In your chart, Mars sits in the ${ord(mars.house)} house (in ${mars.signEn}) — one of the houses (1, 2, 4, 7, 8, 12) associated with Mangal Dosha. So the classical dosha is present."
            paras += "This is not a bad omen. It usually means you bring passion and drive to partnership and do best with a partner of similar strength. Classically it is also cancelled or softened by many common placements, so treat it as guidance, not a verdict."
        } else {
            paras += "In your chart, Mars sits in the ${ord(mars.house)} house (in ${mars.signEn}), which is not a Mangal Dosha house. So the classical dosha is not present."
            paras += "Your Mars energy expresses more freely — a source of courage and initiative in life and relationships."
        }
        return Reading("Mangal Dosha", paras)
    }

    private fun sadeSati(chart: Chart, transit: TransitContext?): Reading {
        val moon = placement(chart, "Moon")
            ?: return Reading("Sade Sati", listOf("The Moon is not placed in this chart, so Sade Sati cannot be assessed."))
        val paras = mutableListOf<String>()
        paras += "Sade Sati is the roughly seven-and-a-half-year period when transiting Saturn passes through the sign before your Moon, your Moon sign itself, and the sign after it. Saturn acts as a patient teacher during this time."
        paras += "Your Moon is in ${moon.signEn}, so Sade Sati is measured from there."
        if (transit != null) {
            val houseFromMoon = ((transit.saturnSignIndex - moon.signIndex + 12) % 12) + 1
            val phase = when (houseFromMoon) {
                12 -> "the rising (first) phase — a time of new responsibilities and inner preparation"
                1 -> "the peak phase — the most demanding stretch, and the one that builds the most maturity"
                2 -> "the setting (final) phase — pressures ease and the rewards of your discipline begin to show"
                else -> null
            }
            paras += if (phase != null) {
                "Transiting Saturn is currently in ${AstroConstants.SIGNS_EN[transit.saturnSignIndex]}, which places you in $phase."
            } else {
                "Transiting Saturn is currently in ${AstroConstants.SIGNS_EN[transit.saturnSignIndex]}, which is outside your Sade Sati window — so you are not in Sade Sati right now."
            }
        } else {
            paras += "To know your exact current phase, the app compares today's Saturn position with your Moon sign."
        }
        paras += "Whatever the phase, Saturn rewards honesty, patience and steady work — this is a period that matures you rather than punishes you."
        return Reading("Sade Sati", paras)
    }

    private enum class Period(val label: String, val word: String) {
        DAY("Today", "today"), WEEK("This Week", "this week"),
        MONTH("This Month", "this month"), YEAR("This Year", "this year")
    }

    private fun horoscope(chart: Chart, transit: TransitContext?, period: Period): Reading {
        val moon = placement(chart, "Moon")
        val paras = mutableListOf<String>()
        if (transit != null && moon != null) {
            // The fast Moon drives the day/week mood; Sun the month; Jupiter/Saturn the year.
            val driver = when (period) {
                Period.DAY, Period.WEEK -> "Moon" to transit.moonSignIndex
                Period.MONTH -> "Sun" to transit.sunSignIndex
                Period.YEAR -> "Jupiter" to transit.jupiterSignIndex
            }
            val houseFromMoon = ((driver.second - moon.signIndex + 12) % 12) + 1
            paras += "For ${period.word}, the transiting ${driver.first} moves through your ${ord(houseFromMoon)} house from the Moon (${area(houseFromMoon)}), so that is where your attention and energy naturally go."
            paras += transitHousePhrase(houseFromMoon, period)
        } else if (moon != null) {
            paras += "For ${period.word}, your ${moon.signEn} Moon sets the emotional tone — you are at your best when your surroundings feel ${SIGN_TRAIT[moon.signIndex]}."
        }
        dashaSentence(chart, "the days ahead")?.let { paras += it }
        paras += "Move with intention rather than haste, and let the smaller wins accumulate."
        return Reading(period.label, paras.ifEmpty { listOf("A steady, reflective ${period.word} — focus on what is in your control.") })
    }

    private fun transitHousePhrase(house: Int, period: Period): String = when (house) {
        1 -> "A time to focus on yourself, your health and fresh starts."
        2 -> "Money, family and the words you choose come into focus."
        3 -> "Courage, communication and short efforts are favoured — good for initiative."
        4 -> "Home, comfort and peace of mind ask for attention."
        5 -> "Creativity, romance and joy are highlighted — make room for them."
        6 -> "Work, routine and health need care; tackle obstacles methodically."
        7 -> "Relationships and partnerships take centre stage."
        8 -> "A phase of change and depth — go slow with shared resources and big decisions."
        9 -> "Luck, learning and travel are supported; keep faith in the bigger picture."
        10 -> "Career and reputation are spotlighted — a good time to be seen doing good work."
        11 -> "Gains, friendships and goals move forward; network and aim higher."
        12 -> "A quieter phase for rest, reflection and letting go of what is finished."
        else -> "Stay balanced and attend to what matters most ${period.word}."
    }
}
