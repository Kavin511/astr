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

    data class Reading(val title: String, val paragraphs: List<String>) {
        fun text(): String = paragraphs.joinToString("\n\n")
    }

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

    // =========================================================================
    // Topic readings
    // =========================================================================

    private fun personality(p: Phrases, chart: Chart, age: Int?): Reading {
        val ascIdx = chart.ascendant.signIndex
        val ascLord = ChartInsights.signLord(ascIdx)
        val moon = placement(chart, "Moon")
        val sun = placement(chart, "Sun")
        val paras = mutableListOf<String>()
        paras += p.persAsc.fmt("sign" to sname(p, ascIdx), "trait" to trait(p, ascIdx), "article" to article(trait(p, ascIdx)))
        paras += planetClause(p, chart, ascLord, p.leadChartRuler) + p.persRulerSuffix
        val moonLine = if (moon != null) p.persMoon.fmt("sign" to sname(p, moon.signIndex), "trait" to trait(p, moon.signIndex)) else ""
        val sunLine = if (sun != null) p.persSun.fmt("sign" to sname(p, sun.signIndex), "trait" to trait(p, sun.signIndex), "article" to article(trait(p, sun.signIndex))) else ""
        paras += (moonLine + sunLine).trim()
        occupantsClause(p, chart, 1)?.let { paras += it }
        yogaClause(p, chart)?.let { paras += it }
        if (age != null) ageMilestone(p, age)?.let { paras += it }
        paras += p.persClose
        return Reading(p.titlePersonality, paras.filter { it.isNotBlank() })
    }

    private fun career(p: Phrases, chart: Chart, age: Int?): Reading {
        val paras = mutableListOf<String>()
        paras += houseClause(p, chart, 10, p.labelCareer)
        occupantsClause(p, chart, 10)?.let { paras += it }
        aspectClause(p, chart, 10)?.let { paras += it }
        paras += planetClause(p, chart, "Saturn", p.leadYour) + p.careerSaturnSuffix
        yogaClause(p, chart, CAREER_YOGAS)?.let { paras += it }
        if (age != null) paras += when {
            age < 22 -> p.careerAgeYoung
            age < 35 -> p.careerAgeEstablish
            age < 50 -> p.careerAgePeak
            else -> p.careerAgeElder
        }.fmt("age" to age.toString())
        val careerSigs = sigsFor(chart, listOf(10), listOf("Sun", "Saturn", "Mercury"))
        timingFor(p, chart, careerSigs, p.topicCareer)?.let { paras += it }
        peakWindow(p, chart, careerSigs, p.topicCareer)?.let { paras += it }
        paras += p.careerClose
        return Reading(p.titleCareer, paras)
    }

    private fun love(p: Phrases, chart: Chart, age: Int?): Reading {
        val paras = mutableListOf<String>()
        paras += houseClause(p, chart, 5, p.labelLove5)
        paras += planetClause(p, chart, "Venus", p.leadYour) + p.loveVenusSuffix
        occupantsClause(p, chart, 5)?.let { paras += it }
        aspectClause(p, chart, 5)?.let { paras += it }
        placement(chart, "Moon")?.let { paras += p.loveMoon.fmt("sign" to sname(p, it.signIndex), "trait" to trait(p, it.signIndex)) }
        timingFor(p, chart, sigsFor(chart, listOf(5, 7), listOf("Venus")), p.topicRomance)?.let { paras += it }
        paras += p.loveClose
        return Reading(p.titleLove, paras)
    }

    private fun marriage(p: Phrases, chart: Chart, age: Int?): Reading {
        val paras = mutableListOf<String>()
        paras += houseClause(p, chart, 7, p.labelMarriage7)
        occupantsClause(p, chart, 7)?.let { paras += it }
        aspectClause(p, chart, 7)?.let { paras += it }
        paras += planetClause(p, chart, "Venus", p.leadYour) + p.marriageVenusSuffix
        placement(chart, "Mars")?.let { mars ->
            if (mars.house in setOf(1, 2, 4, 7, 8, 12)) paras += p.marriageMangal.fmt("ord" to ord(p, mars.house))
        }
        yogaClause(p, chart, MARRIAGE_YOGAS)?.let { paras += it }
        if (age != null) paras += when {
            age < 20 -> p.marriageAgeYoung
            age < 33 -> p.marriageAgeWindow
            age < 45 -> p.marriageAgeDepth
            else -> p.marriageAgeCompanion
        }.fmt("age" to age.toString())
        val marriageSigs = sigsFor(chart, listOf(7), listOf("Venus", "Jupiter"))
        timingFor(p, chart, marriageSigs, p.topicMarriage)?.let { paras += it }
        peakWindow(p, chart, marriageSigs, p.topicMarriage)?.let { paras += it }
        paras += p.marriageClose
        return Reading(p.titleMarriage, paras)
    }

    private fun wealth(p: Phrases, chart: Chart, age: Int?): Reading {
        val paras = mutableListOf<String>()
        paras += houseClause(p, chart, 2, p.labelWealth2)
        paras += houseClause(p, chart, 11, p.labelWealth11)
        occupantsClause(p, chart, 11)?.let { paras += it }
        aspectClause(p, chart, 11)?.let { paras += it }
        paras += planetClause(p, chart, "Jupiter", p.leadYour) + p.wealthJupiterSuffix
        if (age != null) paras += when {
            age < 30 -> p.wealthAgeYoung
            age < 50 -> p.wealthAgePrime
            else -> p.wealthAgePreserve
        }.fmt("age" to age.toString())
        val wealthSigs = sigsFor(chart, listOf(2, 11), listOf("Jupiter", "Venus"))
        timingFor(p, chart, wealthSigs, p.topicFinance)?.let { paras += it }
        peakWindow(p, chart, wealthSigs, p.topicFinance)?.let { paras += it }
        paras += p.wealthClose
        return Reading(p.titleWealth, paras)
    }

    private fun health(p: Phrases, chart: Chart, age: Int?): Reading {
        val paras = mutableListOf<String>()
        paras += houseClause(p, chart, 1, p.labelHealth1)
        val ascLord = ChartInsights.houseLord(chart, 1)
        paras += planetClause(p, chart, ascLord, p.leadYour) + p.healthLordSuffix
        aspectClause(p, chart, 1)?.let { paras += it }
        paras += houseClause(p, chart, 6, p.labelHealth6)
        if (age != null) paras += when {
            age < 30 -> p.healthAgeYoung
            age < 50 -> p.healthAgeMid
            else -> p.healthAgeElder
        }.fmt("age" to age.toString())
        paras += p.healthClose
        return Reading(p.titleHealth, paras)
    }

    private fun family(p: Phrases, chart: Chart, age: Int?): Reading {
        val paras = mutableListOf<String>()
        paras += houseClause(p, chart, 4, p.labelFamily4)
        paras += houseClause(p, chart, 2, p.labelFamily2)
        occupantsClause(p, chart, 4)?.let { paras += it }
        aspectClause(p, chart, 4)?.let { paras += it }
        paras += planetClause(p, chart, "Moon", p.leadYour) + p.familyMoonSuffix
        timingFor(p, chart, sigsFor(chart, listOf(4, 2), listOf("Moon")), p.topicFamily)?.let { paras += it }
        paras += p.familyClose
        return Reading(p.titleFamily, paras)
    }

    private fun education(p: Phrases, chart: Chart, age: Int?): Reading {
        val paras = mutableListOf<String>()
        paras += houseClause(p, chart, 5, p.labelEdu5)
        aspectClause(p, chart, 5)?.let { paras += it }
        paras += planetClause(p, chart, "Mercury", p.leadYour) + p.eduMercurySuffix
        paras += planetClause(p, chart, "Jupiter", p.leadYour) + p.eduJupiterSuffix
        if (age != null) paras += when {
            age < 25 -> p.eduAgeYoung
            age < 40 -> p.eduAgeMid
            else -> p.eduAgeElder
        }.fmt("age" to age.toString())
        val eduSigs = sigsFor(chart, listOf(4, 5), listOf("Mercury", "Jupiter"))
        timingFor(p, chart, eduSigs, p.topicStudy)?.let { paras += it }
        peakWindow(p, chart, eduSigs, p.topicStudy)?.let { paras += it }
        paras += p.eduClose
        return Reading(p.titleEducation, paras)
    }

    private fun remedies(p: Phrases, chart: Chart): Reading {
        val paras = mutableListOf<String>()
        val candidates = chart.planets.filter { it.name in EXALTATION.keys || it.name in setOf("Rahu", "Ketu") }
        val weak = candidates.firstOrNull { c ->
            val debil = EXALTATION[c.name]?.let { (it + 6) % 12 }
            c.signIndex == debil
        } ?: candidates.firstOrNull { it.house in setOf(6, 8, 12) }

        paras += p.remIntro
        if (weak != null) {
            paras += p.remWeak.fmt(
                "planet" to pname(p, weak.name), "sig" to sig(p, weak.name),
                "rem" to (p.remedy[weak.name] ?: ""),
            )
        }
        val (maha, _) = currentDasha(chart)
        if (maha != null) {
            paras += p.remDasha.fmt("lord" to pname(p, maha), "rem" to (p.remedy[maha] ?: ""))
        }
        paras += p.remClose
        return Reading(p.titleRemedies, paras)
    }

    private fun dasha(p: Phrases, chart: Chart, age: Int?): Reading {
        val d = runCatching { VimshottariDasha.compute(chart, Instant.now()) }.getOrNull()
        val current = d?.current ?: return Reading(p.titleDasha, listOf(p.dashaClose))
        val maha = current.maha
        val agePart = if (age != null) p.agePartAtAge.fmt("age" to age.toString()) else p.agePartYou
        val paras = mutableListOf<String>()
        paras += p.dashaCurrent.fmt(
            "agePart" to agePart, "lord" to pname(p, maha.lord),
            "start" to maha.startDate.take(10), "end" to maha.endDate.take(10),
            "theme" to theme(p, maha.lord),
        )
        val (_, antar) = currentDasha(chart)
        if (antar != null) paras += p.dashaAntar.fmt("lord" to pname(p, antar), "theme" to theme(p, antar))
        placement(chart, maha.lord)?.let {
            paras += p.dashaLordHouse.fmt("lord" to pname(p, maha.lord), "ord" to ord(p, it.house), "area" to area(p, it.house))
        }
        val now = Instant.now()
        d.mahaDashas.firstOrNull { parseIso(it.startDate)?.isAfter(now) == true }?.let { next ->
            paras += p.dashaNext.fmt("lord" to pname(p, next.lord), "year" to yearOf(next.startDate), "theme" to theme(p, next.lord))
        }
        if (age != null) ageMilestone(p, age)?.let { paras += it }
        paras += p.dashaClose
        return Reading(p.titleDasha, paras)
    }

    private fun mangalDosha(p: Phrases, chart: Chart): Reading {
        val mars = placement(chart, "Mars") ?: return Reading(p.titleMangal, listOf(p.mdIntro))
        val present = mars.house in setOf(1, 2, 4, 7, 8, 12)
        val paras = mutableListOf(p.mdIntro)
        if (present) {
            paras += p.mdPresent1.fmt("ord" to ord(p, mars.house), "sign" to sname(p, mars.signIndex))
            paras += p.mdPresent2
        } else {
            paras += p.mdAbsent1.fmt("ord" to ord(p, mars.house), "sign" to sname(p, mars.signIndex))
            paras += p.mdAbsent2
        }
        return Reading(p.titleMangal, paras)
    }

    private fun sadeSati(p: Phrases, chart: Chart, transit: TransitContext?): Reading {
        val moon = placement(chart, "Moon") ?: return Reading(p.titleSadeSati, listOf(p.ssIntro))
        val paras = mutableListOf<String>()
        paras += p.ssIntro
        paras += p.ssMoon.fmt("sign" to sname(p, moon.signIndex))
        if (transit != null) {
            val houseFromMoon = ((transit.saturnSignIndex - moon.signIndex + 12) % 12) + 1
            val phase = when (houseFromMoon) {
                12 -> p.ssRising; 1 -> p.ssPeak; 2 -> p.ssSetting; else -> null
            }
            paras += if (phase != null) {
                p.ssTransit.fmt("sign" to sname(p, transit.saturnSignIndex), "phase" to phase)
            } else {
                p.ssOutside.fmt("sign" to sname(p, transit.saturnSignIndex))
            }
        } else {
            paras += p.ssNoTransit
        }
        paras += p.ssClose
        return Reading(p.titleSadeSati, paras)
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
        val paras = mutableListOf<String>()
        if (transit != null && moon != null) {
            val driver = when (period) {
                Period.DAY, Period.WEEK -> "Moon" to transit.moonSignIndex
                Period.MONTH -> "Sun" to transit.sunSignIndex
                Period.YEAR -> "Jupiter" to transit.jupiterSignIndex
            }
            val houseFromMoon = ((driver.second - moon.signIndex + 12) % 12) + 1
            paras += p.horoDriver.fmt(
                "periodWord" to word, "planet" to pname(p, driver.first),
                "ord" to ord(p, houseFromMoon), "area" to area(p, houseFromMoon),
            )
            paras += p.transitHouse.getOrElse(houseFromMoon - 1) { "" }
        } else if (moon != null) {
            paras += p.horoNoTransit.fmt("periodWord" to word, "sign" to sname(p, moon.signIndex), "trait" to trait(p, moon.signIndex))
        }
        val (maha, _) = currentDasha(chart)
        if (maha != null) paras += p.horoDasha.fmt("lord" to pname(p, maha), "theme" to theme(p, maha))
        paras += p.horoClose
        val filtered = paras.filter { it.isNotBlank() }
        return Reading(label, filtered.ifEmpty { listOf(p.horoFallback.fmt("periodWord" to word)) })
    }
}
