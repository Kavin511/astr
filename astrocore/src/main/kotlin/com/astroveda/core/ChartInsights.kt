package com.astroveda.core

import java.time.Instant

/**
 * Pure chart-factor extraction for the readings engine.
 *
 * No Android dependencies, no ephemeris calls — every function is deterministic
 * given a [Chart]. This makes the whole object unit-testable on the JVM without
 * Robolectric.
 *
 * The primary entry point for the AI layer is [factorsFor], which returns a compact,
 * human-readable summary of astrological factors relevant to a given topic. That
 * summary is embedded verbatim in the Gemini prompt so the model grounds its reading
 * in the actual chart rather than inventing details.
 *
 * Classical sign rulerships follow the seven-planet scheme used throughout
 * traditional Jyotish (no outer planets assigned ownership):
 *
 *   Aries / Scorpio → Mars
 *   Taurus / Libra  → Venus
 *   Gemini / Virgo  → Mercury
 *   Cancer          → Moon
 *   Leo             → Sun
 *   Sagittarius / Pisces → Jupiter
 *   Capricorn / Aquarius → Saturn
 */
object ChartInsights {

    // -------------------------------------------------------------------------
    // Classical sign-lord map (signIndex 0..11)
    // -------------------------------------------------------------------------

    private val SIGN_LORDS = mapOf(
        0  to "Mars",     // Aries
        1  to "Venus",    // Taurus
        2  to "Mercury",  // Gemini
        3  to "Moon",     // Cancer
        4  to "Sun",      // Leo
        5  to "Mercury",  // Virgo
        6  to "Venus",    // Libra
        7  to "Mars",     // Scorpio
        8  to "Jupiter",  // Sagittarius
        9  to "Saturn",   // Capricorn
        10 to "Saturn",   // Aquarius
        11 to "Jupiter",  // Pisces
    )

    // -------------------------------------------------------------------------
    // Core helpers
    // -------------------------------------------------------------------------

    /**
     * Classical planetary ruler of [signIndex] (0 = Aries … 11 = Pisces).
     * Throws [IllegalArgumentException] for indices outside 0..11.
     */
    fun signLord(signIndex: Int): String =
        SIGN_LORDS[signIndex]
            ?: throw IllegalArgumentException("signIndex must be 0..11, got $signIndex")

    /**
     * Whole-sign sign index for [house] (1..12) measured from the ascendant.
     *
     * Formula: (ascendant.signIndex + house - 1) % 12
     * House 1 returns the ascendant sign itself; house 13 wraps back to house 1.
     */
    fun houseSign(chart: Chart, house: Int): Int =
        (chart.ascendant.signIndex + house - 1) % 12

    /**
     * Classical planetary ruler of [house] (1..12) in [chart].
     * Derived via [houseSign] then [signLord].
     */
    fun houseLord(chart: Chart, house: Int): String =
        signLord(houseSign(chart, house))

    /**
     * All planets whose whole-sign [Placement.house] equals [house] (1..12).
     * Returns an empty list when no planets occupy the house.
     */
    fun planetsInHouse(chart: Chart, house: Int): List<Placement> =
        chart.planets.filter { it.house == house }

    // -------------------------------------------------------------------------
    // Internal formatting helpers
    // -------------------------------------------------------------------------

    /**
     * One-line description of a planet's placement, e.g.
     * "Venus in Libra, house 7 (retrograde)"
     */
    private fun placementLine(p: Placement): String = buildString {
        append("${p.name} in ${p.signEn}, house ${p.house}")
        if (p.retrograde) append(" (retrograde)")
    }

    /**
     * Describes a house in one line: sign + lord + occupants.
     * e.g. "House 7: Libra (lord: Venus); occupants: Mars, Sun"
     */
    private fun houseLine(chart: Chart, house: Int): String {
        val signIdx = houseSign(chart, house)
        val sign = AstroConstants.SIGNS_EN[signIdx]
        val lord = signLord(signIdx)
        val occupants = planetsInHouse(chart, house)
        val occupantStr = if (occupants.isEmpty()) "none" else occupants.joinToString { it.name }
        return "House $house: $sign (lord: $lord in house ${lordHouseNumber(chart, lord)}); occupants: $occupantStr"
    }

    /** House number where [planetName] actually sits. Returns "?" if not found. */
    private fun lordHouseNumber(chart: Chart, planetName: String): String =
        chart.planets.firstOrNull { it.name == planetName }?.house?.toString() ?: "?"

    /** One-line for a named planet: "Mars in Aries, house 1". */
    private fun namedPlanetLine(chart: Chart, name: String): String =
        chart.planets.firstOrNull { it.name == name }
            ?.let { placementLine(it) }
            ?: "$name: not found in chart"

    /** Maha Dasha lord running at [now], or null when the dasha cannot be determined. */
    private fun currentDashaLord(chart: Chart, now: Instant): String? =
        runCatching {
            VimshottariDasha.compute(chart, now).current?.maha?.lord
        }.getOrNull()

    /** Antar Dasha lord running at [now], or null. */
    private fun currentAntarLord(chart: Chart, now: Instant): String? =
        runCatching {
            val dasha = VimshottariDasha.compute(chart, now).current ?: return@runCatching null
            dasha.antarDashas.firstOrNull { antar ->
                val start = java.time.OffsetDateTime.parse(antar.startDate).toInstant()
                val end = java.time.OffsetDateTime.parse(antar.endDate).toInstant()
                !now.isBefore(start) && now.isBefore(end)
            }?.lord
        }.getOrNull()

    // -------------------------------------------------------------------------
    // Topic factor extraction
    // -------------------------------------------------------------------------

    /**
     * Returns a compact, deterministic factor summary tailored to [topic].
     *
     * Topics recognised (matched case-insensitively by prefix):
     *   career, love, marriage, health, wealth, family, education,
     *   personality, today, week, month, year, dasha, sade_sati, mangal_dosha,
     *   remedies.
     *
     * Any unrecognised topic falls through to the general summary.
     *
     * The returned string is plain text (no markdown) so it embeds cleanly
     * in a Gemini prompt without rendering artefacts. [now] selects the
     * running dasha.
     */
    fun factorsFor(chart: Chart, topic: String, now: Instant = Instant.now()): String {
        val key = topic.lowercase().trim()
        return when {
            key.startsWith("career")         -> careerFactors(chart, now)
            key.startsWith("love")           -> loveFactors(chart, now)
            key.startsWith("marriage")       -> marriageFactors(chart, now)
            key.startsWith("health")         -> healthFactors(chart, now)
            key.startsWith("wealth")         -> wealthFactors(chart, now)
            key.startsWith("family")         -> familyFactors(chart, now)
            key.startsWith("education")      -> educationFactors(chart, now)
            key.startsWith("personality")    -> personalityFactors(chart, now)
            key.startsWith("today")          -> horoscopeFactors(chart, "Today", now)
            key.startsWith("week")           -> horoscopeFactors(chart, "This Week", now)
            key.startsWith("month")          -> horoscopeFactors(chart, "This Month", now)
            key.startsWith("year")           -> horoscopeFactors(chart, "This Year", now)
            key.startsWith("dasha")          -> dashaFactors(chart, now)
            key.startsWith("sade_sati")      -> sadeSatiFactors(chart, now)
            key.startsWith("mangal_dosha")   -> mangalDoshaFactors(chart, now)
            key.startsWith("remedies")       -> remediesFactors(chart, now)
            else                             -> generalFactors(chart, now)
        }
    }

    // -- Topic implementations -------------------------------------------------

    private fun careerFactors(chart: Chart, now: Instant): String = buildString {
        appendLine("CAREER FACTORS:")
        appendLine(houseLine(chart, 10))   // karma bhava
        appendLine(houseLine(chart, 2))    // wealth / income
        appendLine(houseLine(chart, 11))   // gains / ambitions
        appendLine("Saturn: ${namedPlanetLine(chart, "Saturn")}")
        appendLine("Sun (authority, recognition): ${namedPlanetLine(chart, "Sun")}")
        appendMahaAntar(chart, now)
    }

    private fun loveFactors(chart: Chart, now: Instant): String = buildString {
        appendLine("LOVE FACTORS:")
        appendLine(houseLine(chart, 5))    // romance, affection
        appendLine(houseLine(chart, 7))    // partnerships
        appendLine("Venus (relationships): ${namedPlanetLine(chart, "Venus")}")
        appendLine("Moon (emotions): ${namedPlanetLine(chart, "Moon")}")
        appendMahaAntar(chart, now)
    }

    private fun marriageFactors(chart: Chart, now: Instant): String = buildString {
        appendLine("MARRIAGE FACTORS:")
        appendLine(houseLine(chart, 7))    // spouse / partnership
        appendLine("Venus: ${namedPlanetLine(chart, "Venus")}")
        appendLine("Jupiter (blessings, dharma): ${namedPlanetLine(chart, "Jupiter")}")
        appendLine("Mars (Mangal dosha check) — natal house: ${namedPlanetLine(chart, "Mars")}")
        appendMahaAntar(chart, now)
    }

    private fun healthFactors(chart: Chart, now: Instant): String = buildString {
        appendLine("HEALTH FACTORS:")
        appendLine(houseLine(chart, 1))    // lagna / body / vitality
        appendLine(houseLine(chart, 6))    // illness, debts, enemies
        val ascLordName = houseLord(chart, 1)
        appendLine("Ascendant lord ($ascLordName): ${namedPlanetLine(chart, ascLordName)}")
        appendMahaAntar(chart, now)
    }

    private fun wealthFactors(chart: Chart, now: Instant): String = buildString {
        appendLine("WEALTH FACTORS:")
        appendLine(houseLine(chart, 2))    // accumulated wealth, speech
        appendLine(houseLine(chart, 11))   // income, gains
        appendLine("Jupiter (abundance): ${namedPlanetLine(chart, "Jupiter")}")
        appendLine("Venus (material comforts): ${namedPlanetLine(chart, "Venus")}")
        appendMahaAntar(chart, now)
    }

    private fun familyFactors(chart: Chart, now: Instant): String = buildString {
        appendLine("FAMILY FACTORS:")
        appendLine(houseLine(chart, 2))    // immediate family, speech
        appendLine(houseLine(chart, 4))    // mother, home, roots
        appendLine("Moon (nurturing, home): ${namedPlanetLine(chart, "Moon")}")
        appendMahaAntar(chart, now)
    }

    private fun educationFactors(chart: Chart, now: Instant): String = buildString {
        appendLine("EDUCATION FACTORS:")
        appendLine(houseLine(chart, 4))    // schooling, foundational learning
        appendLine(houseLine(chart, 5))    // intellect, creativity, higher studies
        appendLine("Mercury (intellect, communication): ${namedPlanetLine(chart, "Mercury")}")
        appendLine("Jupiter (wisdom, higher learning): ${namedPlanetLine(chart, "Jupiter")}")
        appendMahaAntar(chart, now)
    }

    private fun personalityFactors(chart: Chart, now: Instant): String = buildString {
        appendLine("PERSONALITY FACTORS:")
        val ascSign = AstroConstants.SIGNS_EN[chart.ascendant.signIndex]
        val ascNak = chart.ascendant.nakshatra
        val ascLord = signLord(chart.ascendant.signIndex)
        appendLine("Ascendant: $ascSign ($ascNak nakshatra); lord: $ascLord")
        appendLine("Ascendant lord ($ascLord): ${namedPlanetLine(chart, ascLord)}")
        appendLine("Moon (mind, instincts): ${namedPlanetLine(chart, "Moon")}")
        appendLine("Sun (core identity, ego): ${namedPlanetLine(chart, "Sun")}")
        val firstHousePlanets = planetsInHouse(chart, 1)
        if (firstHousePlanets.isNotEmpty()) {
            appendLine("Planets in 1st house: ${firstHousePlanets.joinToString { it.name }}")
        }
        appendMahaAntar(chart, now)
    }

    private fun horoscopeFactors(chart: Chart, period: String, now: Instant): String = buildString {
        appendLine("$period HOROSCOPE FACTORS:")
        val ascSign = AstroConstants.SIGNS_EN[chart.ascendant.signIndex]
        appendLine("Ascendant: $ascSign")
        appendLine("Moon sign: ${namedPlanetLine(chart, "Moon")}")
        appendLine("Sun sign: ${namedPlanetLine(chart, "Sun")}")
        appendMahaAntar(chart, now)
        appendLine("(Note: real transit positions are supplied separately to the AI prompt.)")
    }

    private fun dashaFactors(chart: Chart, now: Instant): String = buildString {
        appendLine("DASHA FACTORS:")
        val ascSign = AstroConstants.SIGNS_EN[chart.ascendant.signIndex]
        val moonSign = chart.planets.firstOrNull { it.name == "Moon" }?.signEn ?: "unknown"
        appendLine("Ascendant: $ascSign; Moon sign: $moonSign")
        val dasha = runCatching { VimshottariDasha.compute(chart, now) }.getOrNull()
        if (dasha != null) {
            val current = dasha.current
            if (current != null) {
                appendLine("Maha Dasha: ${current.maha.lord} (${current.maha.startDate.take(10)} to ${current.maha.endDate.take(10)})")
                val activeAntar = current.antarDashas.firstOrNull { antar ->
                    val start = java.time.OffsetDateTime.parse(antar.startDate).toInstant()
                    val end = java.time.OffsetDateTime.parse(antar.endDate).toInstant()
                    !now.isBefore(start) && now.isBefore(end)
                }
                if (activeAntar != null) {
                    appendLine("Antar Dasha: ${activeAntar.lord} (ends ${activeAntar.endDate.take(10)})")
                }
                appendLine("All Maha Dashas in this cycle:")
                dasha.mahaDashas.take(9).forEach { md ->
                    appendLine("  ${md.lord}: ${md.startDate.take(10)} to ${md.endDate.take(10)}")
                }
            } else {
                appendLine("Current dasha period could not be determined.")
            }
            appendLine("Moon nakshatra: ${dasha.birthNakshatra}; Nakshatra lord: ${dasha.startingLord}")
        } else {
            appendLine("Dasha computation not available.")
        }
    }

    private fun sadeSatiFactors(chart: Chart, now: Instant): String = buildString {
        appendLine("SADE SATI FACTORS:")
        val moon = chart.planets.firstOrNull { it.name == "Moon" }
        appendLine("Moon sign: ${moon?.signEn ?: "unknown"} (house ${moon?.house ?: "?"})")
        appendLine("(Sade Sati occurs when transiting Saturn moves through the 12th, 1st, and 2nd signs from the natal Moon.)")
        appendLine("Natal Saturn: ${namedPlanetLine(chart, "Saturn")}")
        appendMahaAntar(chart, now)
        appendLine("(Current transit Saturn position is supplied separately to the AI prompt.)")
    }

    private fun mangalDoshaFactors(chart: Chart, now: Instant): String = buildString {
        appendLine("MANGAL DOSHA FACTORS:")
        val mars = chart.planets.firstOrNull { it.name == "Mars" }
        if (mars != null) {
            val doshaHouses = setOf(1, 2, 4, 7, 8, 12)
            val hasMangalDosha = mars.house in doshaHouses
            appendLine("Mars: ${mars.signEn}, house ${mars.house}")
            appendLine("Mangal Dosha present (Mars in house 1/2/4/7/8/12): $hasMangalDosha")
        } else {
            appendLine("Mars: not found in chart")
        }
        appendLine("Venus: ${namedPlanetLine(chart, "Venus")}")
        appendLine("Jupiter: ${namedPlanetLine(chart, "Jupiter")}")
        appendLine(houseLine(chart, 7))
        appendMahaAntar(chart, now)
    }

    private fun remediesFactors(chart: Chart, now: Instant): String = buildString {
        appendLine("REMEDIES CONTEXT FACTORS:")
        val ascLord = houseLord(chart, 1)
        appendLine("Ascendant: ${AstroConstants.SIGNS_EN[chart.ascendant.signIndex]} (lord: $ascLord)")
        appendLine("Ascendant lord ($ascLord): ${namedPlanetLine(chart, ascLord)}")
        appendLine("Moon: ${namedPlanetLine(chart, "Moon")}")
        appendLine("Saturn (karmic planet): ${namedPlanetLine(chart, "Saturn")}")
        appendLine("Mars: ${namedPlanetLine(chart, "Mars")}")
        appendLine("Rahu: ${namedPlanetLine(chart, "Rahu")}")
        appendMahaAntar(chart, now)
    }

    private fun generalFactors(chart: Chart, now: Instant): String = buildString {
        appendLine("GENERAL CHART FACTORS:")
        val ascSign = AstroConstants.SIGNS_EN[chart.ascendant.signIndex]
        val ascNak = chart.ascendant.nakshatra
        val ascLord = signLord(chart.ascendant.signIndex)
        appendLine("Ascendant: $ascSign ($ascNak nakshatra); lord: $ascLord")
        appendLine("Ascendant lord ($ascLord): ${namedPlanetLine(chart, ascLord)}")
        appendLine("Moon: ${namedPlanetLine(chart, "Moon")}")
        appendLine("Sun: ${namedPlanetLine(chart, "Sun")}")
        appendMahaAntar(chart, now)
    }

    // -------------------------------------------------------------------------
    // Shared Maha/Antar Dasha append helper (used by every topic)
    // -------------------------------------------------------------------------

    private fun StringBuilder.appendMahaAntar(chart: Chart, now: Instant) {
        val maha = currentDashaLord(chart, now)
        val antar = currentAntarLord(chart, now)
        if (maha != null) {
            append("Current Maha Dasha lord: $maha")
            if (antar != null) append("; Antar Dasha lord: $antar")
            appendLine()
        }
    }
}
