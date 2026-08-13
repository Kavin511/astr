package com.astroveda.core

import java.time.Instant

/**
 * Deterministic, rule-based Vedic interpretation engine.
 *
 * Given the same [Chart] (and language) this always produces the same reading —
 * no AI, no network, no per-reading cost. Interpretations are composed from
 * classical Jyotish building blocks: the governing house for a topic, its rashi
 * and lord, the lord's placement and dignity, occupying planets, the running
 * Vimshottari dasha, the person's age/life-stage, and dasha timing windows.
 *
 * All user-facing text comes from a [Phrases] pack selected by [lang], so the
 * reading is produced natively in any supported language.
 */
object VedicInterpreter {

    /** A labelled block within a reading — a heading plus its body paragraphs. */
    data class Section(val heading: String, val paragraphs: List<String>)

    /**
     * A full reading, composed of labelled [Section]s (Overview, Strengths,
     * Challenges, Timing, Guidance…). [paragraphs] and [text] flatten the
     * sections so existing callers (share, TTS, tests) keep working.
     */
    data class Reading(val title: String, val sections: List<Section>) {
        /** Every body paragraph across all sections (headings excluded). */
        val paragraphs: List<String> get() = sections.flatMap { it.paragraphs }

        /** Plain-text rendering incl. headings — used for TTS and sharing. */
        fun text(): String = sections.joinToString("\n\n") { s ->
            val body = s.paragraphs.joinToString("\n\n")
            if (s.heading.isBlank()) body else "${s.heading}\n\n$body"
        }
    }

    /**
     * Build a [Section], trimming blanks and dropping the whole section when it
     * would be empty (returns null so callers can [listOfNotNull] it away).
     */
    private fun sec(heading: String, paras: List<String?>): Section? {
        val body = paras.filterNotNull().map { it.trim() }.filter { it.isNotBlank() }
        return if (body.isEmpty()) null else Section(heading, body)
    }

    private fun sec(heading: String, vararg paras: String?): Section? = sec(heading, paras.toList())

    private fun reading(title: String, sections: List<Section?>): Reading =
        Reading(title, sections.filterNotNull().ifEmpty { listOf(Section("", listOf(title))) })

    /** Current transit sign indices (0..11) for the transit-sensitive topics. */
    data class TransitContext(
        val saturnSignIndex: Int,
        val jupiterSignIndex: Int,
        val sunSignIndex: Int,
        val moonSignIndex: Int,
    )

    /**
     * @param ageYears the person's current age (life-stage framing + milestones).
     * @param lang language code ("en","hi","bn",…); falls back to English.
     */
    fun interpret(
        chart: Chart,
        topic: String,
        transit: TransitContext? = null,
        ageYears: Int? = null,
        lang: String = "en",
    ): Reading {
        val p = phrasesFor(lang)
        val key = topic.lowercase().trim()
        return when {
            key.startsWith("personality") -> personality(p, chart, ageYears)
            key.startsWith("career")      -> career(p, chart, ageYears)
            key.startsWith("love")        -> love(p, chart, ageYears)
            key.startsWith("marriage")    -> marriage(p, chart, ageYears)
            key.startsWith("wealth")      -> wealth(p, chart, ageYears)
            key.startsWith("health")      -> health(p, chart, ageYears)
            key.startsWith("family")      -> family(p, chart, ageYears)
            key.startsWith("education")   -> education(p, chart, ageYears)
            key.startsWith("remedies")    -> remedies(p, chart)
            key.startsWith("dasha")       -> dasha(p, chart, ageYears)
            key.startsWith("mangal")      -> mangalDosha(p, chart)
            key.startsWith("sade")        -> sadeSati(p, chart, transit)
            key.startsWith("today")       -> horoscope(p, chart, transit, Period.DAY)
            key.startsWith("week")        -> horoscope(p, chart, transit, Period.WEEK)
            key.startsWith("month")       -> horoscope(p, chart, transit, Period.MONTH)
            key.startsWith("year")        -> horoscope(p, chart, transit, Period.YEAR)
            else                          -> personality(p, chart, ageYears)
        }
    }

    // Exaltation sign index per planet; debilitation is the opposite sign.
    private val EXALTATION = mapOf(
        "Sun" to 0, "Moon" to 1, "Mars" to 9, "Mercury" to 5,
        "Jupiter" to 3, "Venus" to 11, "Saturn" to 6,
    )

    // -- Fragment accessors (fall back gracefully) ----------------------------
    private fun ord(p: Phrases, n: Int) = p.ordHouse.getOrElse(n - 1) { "$n" }
    private fun area(p: Phrases, h: Int) = p.houseArea[h] ?: ""
    private fun sig(p: Phrases, name: String) = p.planetSig[name] ?: ""
    private fun pname(p: Phrases, name: String) = p.planetName[name] ?: name
    private fun trait(p: Phrases, idx: Int) = p.signTrait.getOrElse(idx) { "" }
    private fun sname(p: Phrases, idx: Int) = p.signName.getOrElse(idx) { AstroConstants.SIGNS_EN[idx] }
    private fun theme(p: Phrases, lord: String) = p.dashaTheme[lord] ?: ""

    /**
     * English indefinite article ("a"/"an") for [word]. English templates carry
     * an `{article}` placeholder before a trait; other language packs omit it, so
     * passing this is a harmless no-op there.
     */
    private fun article(word: String): String =
        if (word.trimStart().firstOrNull()?.lowercaseChar() in listOf('a', 'e', 'i', 'o', 'u')) "an" else "a"

    private fun placement(chart: Chart, name: String): Placement? =
        chart.planets.firstOrNull { it.name == name }

    private fun dignityClause(p: Phrases, chart: Chart, planet: String, signIndex: Int): String {
        val exalt = EXALTATION[planet]
        val debil = exalt?.let { (it + 6) % 12 }
        val ownSign = runCatching { ChartInsights.signLord(signIndex) == planet }.getOrDefault(false)
        return when {
            exalt != null && signIndex == exalt -> p.dignityExalted
            debil != null && signIndex == debil ->
                if (Yogas.hasNeechaBhanga(chart, planet)) p.dignityDebilCancelled else p.dignityDebil
            ownSign -> p.dignityOwn
            else -> ""
        }
    }

    /** Placement clause for a planet (no trailing period; callers append a suffix). */
    private fun planetClause(p: Phrases, chart: Chart, name: String, lead: String): String {
        val pl = placement(chart, name) ?: return ""
        return p.planetSits.fmt(
            "lead" to lead, "planet" to pname(p, name), "sig" to sig(p, name),
            "ord" to ord(p, pl.house), "area" to area(p, pl.house),
            "sign" to sname(p, pl.signIndex),
            "dignity" to dignityClause(p, chart, name, pl.signIndex),
            "retro" to if (pl.retrograde) p.retro else "",
        )
    }

    private fun houseClause(p: Phrases, chart: Chart, house: Int, label: String): String {
        val signIdx = ChartInsights.houseSign(chart, house)
        val lord = ChartInsights.signLord(signIdx)
        val lordP = placement(chart, lord)
        val base = p.houseGoverns.fmt(
            "label" to label, "ord" to ord(p, house), "area" to area(p, house),
            "sign" to sname(p, signIdx), "trait" to trait(p, signIdx),
            "article" to article(trait(p, signIdx)),
        )
        val lordPart = when {
            lordP == null -> ""
            lordP.house == house -> p.lordSameHouse.fmt(
                "lord" to pname(p, lord), "dignity" to dignityClause(p, chart, lord, lordP.signIndex),
            )
            else -> p.lordOtherHouse.fmt(
                "lord" to pname(p, lord), "ord" to ord(p, lordP.house),
                "area" to area(p, lordP.house), "dignity" to dignityClause(p, chart, lord, lordP.signIndex),
            )
        }
        return base + lordPart
    }

    private fun occupantsClause(p: Phrases, chart: Chart, house: Int): String? {
        val occ = ChartInsights.planetsInHouse(chart, house)
        if (occ.isEmpty()) return null
        val base = p.occupants.fmt(
            "names" to occ.joinToString(", ") { pname(p, it.name) },
            "sig" to sig(p, occ.first().name),
        )
        return if (occ.size >= 2) base + p.occupantsBlend else base
    }

    // Yoga keys relevant to a specific topic, so Career/Marriage surface only
    // the combinations that bear on that area (Personality shows all).
    private val CAREER_YOGAS =
        setOf("ruchaka", "bhadra", "hamsa", "malavya", "sasa", "budhaAditya", "gajaKesari", "neechaBhanga")
    private val MARRIAGE_YOGAS =
        setOf("malavya", "chandraMangala", "gajaKesari", "kemadruma", "kemadrumaCancelled")

    /** Benefic/malefic drishti onto [house], or null if none aspect it. */
    private fun aspectClause(p: Phrases, chart: Chart, house: Int): String? {
        val asp = runCatching { Aspects.toHouse(chart, house) }.getOrDefault(emptyList())
        if (asp.isEmpty()) return null
        val benefics = asp.filter { it.benefic }.map { pname(p, it.planet) }
        val malefics = asp.filterNot { it.benefic }.map { pname(p, it.planet) }
        val parts = mutableListOf<String>()
        if (benefics.isNotEmpty()) parts += p.aspectBenefic.fmt("names" to benefics.joinToString(", "))
        if (malefics.isNotEmpty()) parts += p.aspectMalefic.fmt("names" to malefics.joinToString(", "))
        return parts.joinToString(" ").ifBlank { null }
    }

    /**
     * A one-paragraph summary of the notable yogas present, or null if none.
     * When [only] is given, restricts the list to topic-relevant yoga keys.
     */
    private fun yogaClause(p: Phrases, chart: Chart, only: Set<String>? = null): String? {
        val yogas = runCatching { Yogas.detect(chart) }.getOrDefault(emptyList())
            .let { list -> if (only == null) list else list.filter { it.key in only } }
        if (yogas.isEmpty()) return null
        return buildString {
            append(p.yogaIntro)
            yogas.forEach { y ->
                append("\n")
                append(p.yogaLine.fmt("name" to (p.yogaName[y.key] ?: y.key), "desc" to (p.yogaDesc[y.key] ?: "")))
            }
        }
    }

    // -- Timing (dasha windows) ----------------------------------------------

    private fun parseIso(iso: String): Instant? =
        runCatching { java.time.OffsetDateTime.parse(iso).toInstant() }.getOrNull()

    private fun yearOf(iso: String): String = iso.take(4)

    private fun sigsFor(chart: Chart, houses: List<Int>, karakas: List<String>): Set<String> =
        (houses.map { ChartInsights.houseLord(chart, it) } + karakas).toSet()

    private fun timingFor(p: Phrases, chart: Chart, sigs: Set<String>, topicWord: String): String? {
        val res = runCatching { VimshottariDasha.compute(chart, Instant.now()) }.getOrNull() ?: return null
        val now = Instant.now()
        val currentMaha = res.current?.maha
        if (currentMaha != null && currentMaha.lord in sigs) {
            return p.timingNow.fmt(
                "lord" to pname(p, currentMaha.lord), "topicWord" to topicWord,
                "year" to yearOf(currentMaha.endDate),
            )
        }
        res.mahaDashas.firstOrNull { it.lord in sigs && parseIso(it.startDate)?.isAfter(now) == true }?.let { next ->
            return p.timingNext.fmt(
                "topicWord" to topicWord, "lord" to pname(p, next.lord),
                "y1" to yearOf(next.startDate), "y2" to yearOf(next.endDate),
            )
        }
        res.current?.antarDashas?.firstOrNull { it.lord in sigs && parseIso(it.startDate)?.isAfter(now) == true }?.let { a ->
            return p.timingAntar.fmt(
                "lord" to pname(p, a.lord), "ym" to a.startDate.take(7), "topicWord" to topicWord,
            )
        }
        return null
    }

    /**
     * Names the strongest sub-period (antardasha) for a topic: within the current
     * maha if its lord supports the topic, else within the next supportive maha —
     * the earliest still-open sub-period ruled by a *different* significator.
     * Returns null when no such window exists.
     */
    private fun peakWindow(p: Phrases, chart: Chart, sigs: Set<String>, topicWord: String): String? {
        val res = runCatching { VimshottariDasha.compute(chart, Instant.now()) }.getOrNull() ?: return null
        val now = Instant.now()
        val maha = res.current?.maha?.takeIf { it.lord in sigs }
            ?: res.mahaDashas.firstOrNull { it.lord in sigs && parseIso(it.startDate)?.isAfter(now) == true }
            ?: return null
        val antars = runCatching { VimshottariDasha.antarsOf(maha) }.getOrNull() ?: return null
        val best = antars.firstOrNull {
            it.lord != maha.lord && it.lord in sigs && parseIso(it.endDate)?.isAfter(now) == true
        } ?: return null
        return p.timingPeak.fmt(
            "topicWord" to topicWord, "lord" to pname(p, best.lord),
            "y1" to yearOf(best.startDate), "y2" to yearOf(best.endDate),
        )
    }

    private fun currentDasha(chart: Chart): Pair<String?, String?> {
        val d = runCatching { VimshottariDasha.compute(chart, Instant.now()) }.getOrNull()
            ?: return null to null
        val maha = d.current?.maha?.lord
        val now = Instant.now()
        val antar = d.current?.antarDashas?.firstOrNull { a ->
            runCatching {
                val s = java.time.OffsetDateTime.parse(a.startDate).toInstant()
                val e = java.time.OffsetDateTime.parse(a.endDate).toInstant()
                !now.isBefore(s) && now.isBefore(e)
            }.getOrDefault(false)
        }?.lord
        return maha to antar
    }

    private fun ageMilestone(p: Phrases, age: Int): String? = when {
        age in 28..31 -> p.saturnReturn1
        age in 57..60 -> p.saturnReturn2
        age % 12 <= 1 || age % 12 == 11 -> p.jupiterReturn  // ±1 yr around each 12-yr return
        else -> null
    }

    // -- Strengths & challenges detectors ------------------------------------

    /** The planets that matter for a topic: its significators + the lords of its houses. */
    private fun relevantPlanets(chart: Chart, houses: List<Int>, karakas: List<String>): List<String> =
        (karakas + houses.map { ChartInsights.houseLord(chart, it) }).distinct()

    private fun isExalted(planet: String, signIndex: Int) = EXALTATION[planet] == signIndex
    private fun isDebilitated(planet: String, signIndex: Int) =
        EXALTATION[planet]?.let { (it + 6) % 12 } == signIndex
    private fun isOwnSign(planet: String, signIndex: Int) =
        runCatching { ChartInsights.signLord(signIndex) == planet }.getOrDefault(false)

    /**
     * A "Your Strengths" section: exalted/own-sign significators, plus a benefic
     * drishti on the anchor house. Falls back to a "built, not inherited" note so
     * the section is never empty. Capped at two placement lines to stay readable.
     */
    private fun strengthsSection(
        p: Phrases, chart: Chart, houses: List<Int>, karakas: List<String>, anchor: Int,
    ): Section? {
        val paras = mutableListOf<String>()
        for (name in relevantPlanets(chart, houses, karakas)) {
            if (paras.size >= 2) break
            val pl = placement(chart, name) ?: continue
            when {
                isExalted(name, pl.signIndex) -> paras += p.strengthExalted.fmt(
                    "planet" to pname(p, name), "word" to p.dignityWordExalted,
                    "ord" to ord(p, pl.house), "sig" to sig(p, name),
                )
                isOwnSign(name, pl.signIndex) -> paras += p.strengthOwnSign.fmt(
                    "planet" to pname(p, name), "ord" to ord(p, pl.house), "sig" to sig(p, name),
                )
            }
        }
        val benefics = runCatching { Aspects.toHouse(chart, anchor) }.getOrDefault(emptyList())
            .filter { it.benefic }.map { pname(p, it.planet) }
        if (paras.size < 3 && benefics.isNotEmpty()) {
            paras += p.strengthBenefic.fmt("names" to benefics.joinToString(", "), "area" to area(p, anchor))
        }
        if (paras.isEmpty()) paras += p.strengthNone
        return sec(p.hdgStrengths, paras)
    }

    /**
     * A "Challenges & Growth" section: debilitated significators, significators
     * parked in a dusthana (6/8/12), and a malefic drishti on the anchor house.
     * Framed as growth, never doom, and falls back to a "no major affliction" note.
     */
    private fun challengesSection(
        p: Phrases, chart: Chart, houses: List<Int>, karakas: List<String>, anchor: Int,
    ): Section? {
        val paras = mutableListOf<String>()
        for (name in relevantPlanets(chart, houses, karakas)) {
            if (paras.size >= 2) break
            val pl = placement(chart, name) ?: continue
            when {
                isDebilitated(name, pl.signIndex) && !Yogas.hasNeechaBhanga(chart, name) ->
                    paras += p.challengeDebil.fmt(
                        "planet" to pname(p, name), "sig" to sig(p, name), "ord" to ord(p, pl.house),
                    )
                pl.house in setOf(6, 8, 12) -> paras += p.challengeDusthana.fmt(
                    "planet" to pname(p, name), "sig" to sig(p, name),
                    "ord" to ord(p, pl.house), "area" to area(p, pl.house),
                )
            }
        }
        val malefics = runCatching { Aspects.toHouse(chart, anchor) }.getOrDefault(emptyList())
            .filterNot { it.benefic }.map { pname(p, it.planet) }
        if (paras.size < 2 && malefics.isNotEmpty()) {
            paras += p.challengeMalefic.fmt("names" to malefics.joinToString(", "))
        }
        if (paras.isEmpty()) paras += p.challengeNone
        return sec(p.hdgChallenges, listOf(p.challengesIntro) + paras)
    }

    /** One-line trait for a nakshatra, falling back to blank when untranslated. */
    private fun nakTrait(p: Phrases, nak: String) = p.nakshatraTrait[nak] ?: ""

    /** Localized nakshatra name, falling back to the engine's Sanskrit name. */
    private fun nakName(p: Phrases, nak: String) = p.nakshatraName[nak] ?: nak

    // =========================================================================
    // Topic readings
    // =========================================================================

    private fun personality(p: Phrases, chart: Chart, age: Int?): Reading {
        val ascIdx = chart.ascendant.signIndex
        val ascLord = ChartInsights.signLord(ascIdx)
        val moon = placement(chart, "Moon")
        val sun = placement(chart, "Sun")

        val overview = sec(p.hdgOverview,
            p.persAsc.fmt("sign" to sname(p, ascIdx), "trait" to trait(p, ascIdx), "article" to article(trait(p, ascIdx))),
            planetClause(p, chart, ascLord, p.leadChartRuler) + p.persRulerSuffix,
            occupantsClause(p, chart, 1),
        )
        val innerNature = sec(p.hdgInnerNature,
            sun?.let { p.persSun.fmt("sign" to sname(p, it.signIndex), "trait" to trait(p, it.signIndex), "article" to article(trait(p, it.signIndex))) }?.trimStart(),
            moon?.let { p.persMoon.fmt("sign" to sname(p, it.signIndex), "trait" to trait(p, it.signIndex)) },
        )
        val birthStar = sec(p.hdgBirthStar,
            p.birthStar.fmt(
                "nak" to nakName(p, chart.ascendant.nakshatra), "pada" to chart.ascendant.pada.toString(),
                "lord" to pname(p, chart.ascendant.nakshatraLord), "trait" to nakTrait(p, chart.ascendant.nakshatra),
            ),
            moon?.let { p.birthStarMoon.fmt("nak" to nakName(p, it.nakshatra), "trait" to nakTrait(p, it.nakshatra)) },
        )
        val yogas = yogaClause(p, chart)?.let { sec(p.hdgYogas, it) }
        val strengths = strengthsSection(p, chart, listOf(1), listOf(ascLord, "Sun", "Moon"), 1)
        val challenges = challengesSection(p, chart, listOf(1), listOf(ascLord, "Sun", "Moon"), 1)
        val guidance = sec(p.hdgGuidance,
            if (age != null) ageMilestone(p, age) else null,
            p.persClose,
        )
        return reading(p.titlePersonality, listOf(overview, innerNature, birthStar, yogas, strengths, challenges, guidance))
    }

    private fun career(p: Phrases, chart: Chart, age: Int?): Reading {
        val overview = sec(p.hdgWork,
            houseClause(p, chart, 10, p.labelCareer),
            occupantsClause(p, chart, 10),
            aspectClause(p, chart, 10),
            planetClause(p, chart, "Saturn", p.leadYour) + p.careerSaturnSuffix,
        )
        val yogas = yogaClause(p, chart, CAREER_YOGAS)?.let { sec(p.hdgYogas, it) }
        val strengths = strengthsSection(p, chart, listOf(10), listOf("Sun", "Saturn", "Mercury"), 10)
        val challenges = challengesSection(p, chart, listOf(10), listOf("Sun", "Saturn", "Mercury"), 10)
        val careerSigs = sigsFor(chart, listOf(10), listOf("Sun", "Saturn", "Mercury"))
        val timing = sec(p.hdgTiming,
            timingFor(p, chart, careerSigs, p.topicCareer),
            peakWindow(p, chart, careerSigs, p.topicCareer),
        )
        val guidance = sec(p.hdgGuidance,
            if (age != null) when {
                age < 22 -> p.careerAgeYoung
                age < 35 -> p.careerAgeEstablish
                age < 50 -> p.careerAgePeak
                else -> p.careerAgeElder
            }.fmt("age" to age.toString()) else null,
            p.careerClose,
        )
        return reading(p.titleCareer, listOf(overview, yogas, strengths, challenges, timing, guidance))
    }

    private fun love(p: Phrases, chart: Chart, age: Int?): Reading {
        val overview = sec(p.hdgHeart,
            houseClause(p, chart, 5, p.labelLove5),
            planetClause(p, chart, "Venus", p.leadYour) + p.loveVenusSuffix,
            occupantsClause(p, chart, 5),
            aspectClause(p, chart, 5),
            placement(chart, "Moon")?.let { p.loveMoon.fmt("sign" to sname(p, it.signIndex), "trait" to trait(p, it.signIndex)) },
        )
        val strengths = strengthsSection(p, chart, listOf(5, 7), listOf("Venus", "Moon"), 5)
        val challenges = challengesSection(p, chart, listOf(5, 7), listOf("Venus", "Moon"), 5)
        val timing = sec(p.hdgTiming,
            timingFor(p, chart, sigsFor(chart, listOf(5, 7), listOf("Venus")), p.topicRomance),
        )
        val guidance = sec(p.hdgGuidance, p.loveClose)
        return reading(p.titleLove, listOf(overview, strengths, challenges, timing, guidance))
    }

    private fun marriage(p: Phrases, chart: Chart, age: Int?): Reading {
        val overview = sec(p.hdgPartner,
            houseClause(p, chart, 7, p.labelMarriage7),
            occupantsClause(p, chart, 7),
            aspectClause(p, chart, 7),
            planetClause(p, chart, "Venus", p.leadYour) + p.marriageVenusSuffix,
            placement(chart, "Mars")?.let { mars ->
                if (mars.house in setOf(1, 2, 4, 7, 8, 12)) p.marriageMangal.fmt("ord" to ord(p, mars.house)) else null
            },
        )
        val yogas = yogaClause(p, chart, MARRIAGE_YOGAS)?.let { sec(p.hdgYogas, it) }
        val strengths = strengthsSection(p, chart, listOf(7), listOf("Venus", "Jupiter"), 7)
        val challenges = challengesSection(p, chart, listOf(7), listOf("Venus", "Jupiter", "Mars"), 7)
        val marriageSigs = sigsFor(chart, listOf(7), listOf("Venus", "Jupiter"))
        val timing = sec(p.hdgTiming,
            if (age != null) when {
                age < 20 -> p.marriageAgeYoung
                age < 33 -> p.marriageAgeWindow
                age < 45 -> p.marriageAgeDepth
                else -> p.marriageAgeCompanion
            }.fmt("age" to age.toString()) else null,
            timingFor(p, chart, marriageSigs, p.topicMarriage),
            peakWindow(p, chart, marriageSigs, p.topicMarriage),
        )
        val guidance = sec(p.hdgGuidance, p.marriageClose)
        return reading(p.titleMarriage, listOf(overview, yogas, strengths, challenges, timing, guidance))
    }

    private fun wealth(p: Phrases, chart: Chart, age: Int?): Reading {
        val overview = sec(p.hdgMoney,
            houseClause(p, chart, 2, p.labelWealth2),
            houseClause(p, chart, 11, p.labelWealth11),
            occupantsClause(p, chart, 11),
            aspectClause(p, chart, 11),
            planetClause(p, chart, "Jupiter", p.leadYour) + p.wealthJupiterSuffix,
        )
        val strengths = strengthsSection(p, chart, listOf(2, 11), listOf("Jupiter", "Venus", "Mercury"), 11)
        val challenges = challengesSection(p, chart, listOf(2, 11), listOf("Jupiter", "Venus", "Mercury"), 2)
        val wealthSigs = sigsFor(chart, listOf(2, 11), listOf("Jupiter", "Venus"))
        val timing = sec(p.hdgTiming,
            if (age != null) when {
                age < 30 -> p.wealthAgeYoung
                age < 50 -> p.wealthAgePrime
                else -> p.wealthAgePreserve
            }.fmt("age" to age.toString()) else null,
            timingFor(p, chart, wealthSigs, p.topicFinance),
            peakWindow(p, chart, wealthSigs, p.topicFinance),
        )
        val guidance = sec(p.hdgGuidance, p.wealthClose)
        return reading(p.titleWealth, listOf(overview, strengths, challenges, timing, guidance))
    }

    private fun health(p: Phrases, chart: Chart, age: Int?): Reading {
        val ascLord = ChartInsights.houseLord(chart, 1)
        val overview = sec(p.hdgVitality,
            houseClause(p, chart, 1, p.labelHealth1),
            planetClause(p, chart, ascLord, p.leadYour) + p.healthLordSuffix,
            aspectClause(p, chart, 1),
        )
        val careArea = sec(p.hdgCareArea,
            houseClause(p, chart, 6, p.labelHealth6),
            occupantsClause(p, chart, 6),
        )
        val challenges = challengesSection(p, chart, listOf(1, 6), listOf(ascLord, "Sun", "Mars"), 1)
        val guidance = sec(p.hdgGuidance,
            if (age != null) when {
                age < 30 -> p.healthAgeYoung
                age < 50 -> p.healthAgeMid
                else -> p.healthAgeElder
            }.fmt("age" to age.toString()) else null,
            p.healthClose,
        )
        return reading(p.titleHealth, listOf(overview, careArea, challenges, guidance))
    }

    private fun family(p: Phrases, chart: Chart, age: Int?): Reading {
        val overview = sec(p.hdgHome,
            houseClause(p, chart, 4, p.labelFamily4),
            houseClause(p, chart, 2, p.labelFamily2),
            occupantsClause(p, chart, 4),
            aspectClause(p, chart, 4),
            planetClause(p, chart, "Moon", p.leadYour) + p.familyMoonSuffix,
        )
        val strengths = strengthsSection(p, chart, listOf(4, 2), listOf("Moon", "Venus"), 4)
        val challenges = challengesSection(p, chart, listOf(4, 2), listOf("Moon", "Venus"), 4)
        val timing = sec(p.hdgTiming,
            timingFor(p, chart, sigsFor(chart, listOf(4, 2), listOf("Moon")), p.topicFamily),
        )
        val guidance = sec(p.hdgGuidance, p.familyClose)
        return reading(p.titleFamily, listOf(overview, strengths, challenges, timing, guidance))
    }

    private fun education(p: Phrases, chart: Chart, age: Int?): Reading {
        val overview = sec(p.hdgLearning,
            houseClause(p, chart, 5, p.labelEdu5),
            aspectClause(p, chart, 5),
            planetClause(p, chart, "Mercury", p.leadYour) + p.eduMercurySuffix,
            planetClause(p, chart, "Jupiter", p.leadYour) + p.eduJupiterSuffix,
        )
        val strengths = strengthsSection(p, chart, listOf(4, 5), listOf("Mercury", "Jupiter"), 5)
        val challenges = challengesSection(p, chart, listOf(4, 5), listOf("Mercury", "Jupiter"), 5)
        val eduSigs = sigsFor(chart, listOf(4, 5), listOf("Mercury", "Jupiter"))
        val timing = sec(p.hdgTiming,
            if (age != null) when {
                age < 25 -> p.eduAgeYoung
                age < 40 -> p.eduAgeMid
                else -> p.eduAgeElder
            }.fmt("age" to age.toString()) else null,
            timingFor(p, chart, eduSigs, p.topicStudy),
            peakWindow(p, chart, eduSigs, p.topicStudy),
        )
        val guidance = sec(p.hdgGuidance, p.eduClose)
        return reading(p.titleEducation, listOf(overview, strengths, challenges, timing, guidance))
    }

    private fun remedies(p: Phrases, chart: Chart): Reading {
        val candidates = chart.planets.filter { it.name in EXALTATION.keys || it.name in setOf("Rahu", "Ketu") }
        val weak = candidates.firstOrNull { c ->
            val debil = EXALTATION[c.name]?.let { (it + 6) % 12 }
            c.signIndex == debil
        } ?: candidates.firstOrNull { it.house in setOf(6, 8, 12) }
        val (maha, _) = currentDasha(chart)

        val intro = sec(p.hdgOverview, p.remIntro)
        val practices = sec(p.hdgRemedy,
            weak?.let {
                p.remWeak.fmt("planet" to pname(p, it.name), "sig" to sig(p, it.name), "rem" to (p.remedy[it.name] ?: ""))
            },
            maha?.let { p.remDasha.fmt("lord" to pname(p, it), "rem" to (p.remedy[it] ?: "")) },
            p.remClose,
        )
        return reading(p.titleRemedies, listOf(intro, practices))
    }

    private fun dasha(p: Phrases, chart: Chart, age: Int?): Reading {
        val d = runCatching { VimshottariDasha.compute(chart, Instant.now()) }.getOrNull()
        val current = d?.current ?: return reading(p.titleDasha, listOf(sec(p.hdgOverview, p.dashaClose)))
        val maha = current.maha
        val agePart = if (age != null) p.agePartAtAge.fmt("age" to age.toString()) else p.agePartYou
        val (_, antar) = currentDasha(chart)
        val currentSec = sec(p.hdgOverview,
            p.dashaCurrent.fmt(
                "agePart" to agePart, "lord" to pname(p, maha.lord),
                "start" to maha.startDate.take(10), "end" to maha.endDate.take(10),
                "theme" to theme(p, maha.lord),
            ),
            if (antar != null) p.dashaAntar.fmt("lord" to pname(p, antar), "theme" to theme(p, antar)) else null,
            placement(chart, maha.lord)?.let {
                p.dashaLordHouse.fmt("lord" to pname(p, maha.lord), "ord" to ord(p, it.house), "area" to area(p, it.house))
            },
        )
        val now = Instant.now()
        val outlook = sec(p.hdgOutlook,
            d.mahaDashas.firstOrNull { parseIso(it.startDate)?.isAfter(now) == true }?.let { next ->
                p.dashaNext.fmt("lord" to pname(p, next.lord), "year" to yearOf(next.startDate), "theme" to theme(p, next.lord))
            },
            if (age != null) ageMilestone(p, age) else null,
            p.dashaClose,
        )
        return reading(p.titleDasha, listOf(currentSec, outlook))
    }

    private fun mangalDosha(p: Phrases, chart: Chart): Reading {
        val mars = placement(chart, "Mars") ?: return reading(p.titleMangal, listOf(sec(p.hdgOverview, p.mdIntro)))
        val present = mars.house in setOf(1, 2, 4, 7, 8, 12)
        val intro = sec(p.hdgOverview, p.mdIntro)
        val placementSec = sec(p.hdgPlacement,
            if (present) p.mdPresent1.fmt("ord" to ord(p, mars.house), "sign" to sname(p, mars.signIndex))
            else p.mdAbsent1.fmt("ord" to ord(p, mars.house), "sign" to sname(p, mars.signIndex)),
            if (present) p.mdPresent2 else p.mdAbsent2,
        )
        return reading(p.titleMangal, listOf(intro, placementSec))
    }

    private fun sadeSati(p: Phrases, chart: Chart, transit: TransitContext?): Reading {
        val moon = placement(chart, "Moon") ?: return reading(p.titleSadeSati, listOf(sec(p.hdgOverview, p.ssIntro)))
        val intro = sec(p.hdgOverview,
            p.ssIntro,
            p.ssMoon.fmt("sign" to sname(p, moon.signIndex)),
        )
        val phaseLine = if (transit != null) {
            val houseFromMoon = ((transit.saturnSignIndex - moon.signIndex + 12) % 12) + 1
            val phase = when (houseFromMoon) {
                12 -> p.ssRising; 1 -> p.ssPeak; 2 -> p.ssSetting; else -> null
            }
            if (phase != null) p.ssTransit.fmt("sign" to sname(p, transit.saturnSignIndex), "phase" to phase)
            else p.ssOutside.fmt("sign" to sname(p, transit.saturnSignIndex))
        } else {
            p.ssNoTransit
        }
        val status = sec(p.hdgTiming, phaseLine, p.ssClose)
        return reading(p.titleSadeSati, listOf(intro, status))
    }

    private enum class Period { DAY, WEEK, MONTH, YEAR }

    private fun horoscope(p: Phrases, chart: Chart, transit: TransitContext?, period: Period): Reading {
        val label = when (period) {
            Period.DAY -> p.periodDay; Period.WEEK -> p.periodWeek
            Period.MONTH -> p.periodMonth; Period.YEAR -> p.periodYear
        }
        val word = when (period) {
            Period.DAY -> p.periodDayWord; Period.WEEK -> p.periodWeekWord
            Period.MONTH -> p.periodMonthWord; Period.YEAR -> p.periodYearWord
        }
        val moon = placement(chart, "Moon")
        val focus = mutableListOf<String?>()
        if (transit != null && moon != null) {
            val driver = when (period) {
                Period.DAY, Period.WEEK -> "Moon" to transit.moonSignIndex
                Period.MONTH -> "Sun" to transit.sunSignIndex
                Period.YEAR -> "Jupiter" to transit.jupiterSignIndex
            }
            val houseFromMoon = ((driver.second - moon.signIndex + 12) % 12) + 1
            focus += p.horoDriver.fmt(
                "periodWord" to word, "planet" to pname(p, driver.first),
                "ord" to ord(p, houseFromMoon), "area" to area(p, houseFromMoon),
            )
            focus += p.transitHouse.getOrElse(houseFromMoon - 1) { "" }
        } else if (moon != null) {
            focus += p.horoNoTransit.fmt("periodWord" to word, "sign" to sname(p, moon.signIndex), "trait" to trait(p, moon.signIndex))
        }
        val (maha, _) = currentDasha(chart)
        val overview = sec(p.hdgOverview, focus)
        val guidance = sec(p.hdgGuidance,
            if (maha != null) p.horoDasha.fmt("lord" to pname(p, maha), "theme" to theme(p, maha)) else null,
            p.horoClose,
        )
        val r = reading(label, listOf(overview, guidance))
        return if (r.paragraphs.isEmpty()) {
            reading(label, listOf(sec(p.hdgOverview, p.horoFallback.fmt("periodWord" to word))))
        } else {
            r
        }
    }
}
