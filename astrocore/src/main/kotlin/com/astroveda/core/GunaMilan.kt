package com.astroveda.core

/** Vashya (control) group of a Moon sign, in the order [GunaMilan] scores them. */
enum class Vashya { CHATUSHPADA, MANAV, JALCHAR, VANCHAR, KEETA }

/** Classical band of a Guna Milan total. */
enum class MatchBand { NOT_RECOMMENDED, AVERAGE, GOOD, EXCELLENT }

/** What each koota compared: the structured form of [KootaResult.detail]. */
sealed interface KootaFacts {
    data class Varnas(val groom: Varna, val bride: Varna) : KootaFacts
    data class Vashyas(val groom: Vashya, val bride: Vashya) : KootaFacts
    data class Taras(val groomToBrideAuspicious: Boolean, val brideToGroomAuspicious: Boolean) : KootaFacts
    data class Yonis(val groom: Yoni, val bride: Yoni) : KootaFacts
    data class Maitri(val groomLord: String, val brideLord: String, val groomView: Relation, val brideView: Relation) : KootaFacts
    data class Ganas(val groom: Gana, val bride: Gana) : KootaFacts
    data class Bhakoot(val brideFromGroom: Int, val groomFromBride: Int, val dosha: Boolean) : KootaFacts
    data class Nadis(val groom: Nadi, val bride: Nadi, val dosha: Boolean) : KootaFacts
}

/**
 * Guna Milan (Ashtakoot) — 36-point compatibility + Mangal Dosha.
 * Ported verbatim from engine/kundli/matchmaking.py, including the koota tables.
 *
 * Confidence (see the Python module + engine README):
 *   RULE-BASED (high):     Varna, Tara, Bhakoot, Nadi
 *   LOOKUP-MATRIX (verify): Vashya, Yoni, Graha Maitri, Gana
 * The golden-vector tests assert every koota score against the Python reference.
 */
object GunaMilan {

    private fun floorMod(a: Int, m: Int): Int = ((a % m) + m) % m

    // --- Varna (max 1) : Kshatriya 3 / Vaishya 2 / Shudra 1 / Brahmin 4 -------
    internal val VARNA_BY_SIGN = mapOf(
        0 to 3, 4 to 3, 8 to 3,
        1 to 2, 5 to 2, 9 to 2,
        2 to 1, 6 to 1, 10 to 1,
        3 to 4, 7 to 4, 11 to 4,
    )

    // --- Vashya (max 2) : 0 Chatushpada 1 Manav 2 Jalchar 3 Vanchar 4 Keeta ---
    private val VASHYA_GROUP_BY_SIGN = mapOf(
        0 to 0, 1 to 0,
        2 to 1, 5 to 1, 6 to 1, 10 to 1,
        3 to 2, 11 to 2,
        4 to 3,
        7 to 4,
        8 to 1,   // Sagittarius (whole-sign approximation)
        9 to 0,   // Capricorn (whole-sign approximation)
    )
    private val VASHYA_MATRIX = arrayOf(
        doubleArrayOf(2.0, 1.0, 1.0, 0.0, 1.0),
        doubleArrayOf(1.0, 2.0, 1.0, 0.0, 1.0),
        doubleArrayOf(1.0, 1.0, 2.0, 1.0, 1.0),
        doubleArrayOf(1.0, 0.0, 1.0, 2.0, 1.0),
        doubleArrayOf(1.0, 1.0, 1.0, 1.0, 2.0),
    )

    // --- Tara (max 3) --------------------------------------------------------
    private val BAD_TARA_REMAINDERS = setOf(3, 5, 7)

    // --- Yoni (max 4) --------------------------------------------------------
    private val YONI_ANIMALS = listOf(
        "Horse", "Elephant", "Sheep", "Serpent", "Dog", "Cat", "Rat",
        "Cow", "Buffalo", "Tiger", "Deer", "Monkey", "Mongoose", "Lion",
    )
    internal val YONI_BY_NAKSHATRA = intArrayOf(
        0, 1, 2, 3, 3, 4, 5, 2, 5, 6, 6, 7, 8, 9, 8, 9, 10, 10, 4, 11, 12, 11,
        13, 0, 13, 7, 1,
    )
    private val YONI_MORTAL_ENEMIES = setOf(
        setOf(5, 6), setOf(7, 9), setOf(1, 13), setOf(0, 8),
        setOf(4, 10), setOf(3, 12), setOf(11, 2),
    )

    private fun yoniScore(a: Int, b: Int): Double = when {
        a == b -> 4.0
        setOf(a, b) in YONI_MORTAL_ENEMIES -> 0.0
        else -> 2.0
    }

    // --- Graha Maitri (max 5) ------------------------------------------------
    private val SIGN_LORD = listOf(
        "Mars", "Venus", "Mercury", "Moon", "Sun", "Mercury",
        "Venus", "Mars", "Jupiter", "Saturn", "Saturn", "Jupiter",
    )
    internal val FRIENDSHIP = mapOf(
        "Sun" to mapOf("Moon" to "F", "Mars" to "F", "Jupiter" to "F", "Mercury" to "N", "Venus" to "E", "Saturn" to "E", "Sun" to "F"),
        "Moon" to mapOf("Sun" to "F", "Mercury" to "F", "Mars" to "N", "Jupiter" to "N", "Venus" to "N", "Saturn" to "N", "Moon" to "F"),
        "Mars" to mapOf("Sun" to "F", "Moon" to "F", "Jupiter" to "F", "Venus" to "N", "Saturn" to "N", "Mercury" to "E", "Mars" to "F"),
        "Mercury" to mapOf("Sun" to "F", "Venus" to "F", "Mars" to "N", "Jupiter" to "N", "Saturn" to "N", "Moon" to "E", "Mercury" to "F"),
        "Jupiter" to mapOf("Sun" to "F", "Moon" to "F", "Mars" to "F", "Saturn" to "N", "Mercury" to "E", "Venus" to "E", "Jupiter" to "F"),
        "Venus" to mapOf("Mercury" to "F", "Saturn" to "F", "Mars" to "N", "Jupiter" to "N", "Sun" to "E", "Moon" to "E", "Venus" to "F"),
        "Saturn" to mapOf("Mercury" to "F", "Venus" to "F", "Jupiter" to "N", "Sun" to "E", "Moon" to "E", "Mars" to "E", "Saturn" to "F"),
    )
    private val MAITRI_SCORE = mapOf(
        ("F" to "F") to 5.0,
        ("F" to "N") to 4.0, ("N" to "F") to 4.0,
        ("N" to "N") to 3.0,
        ("F" to "E") to 1.0, ("E" to "F") to 1.0,
        ("N" to "E") to 0.5, ("E" to "N") to 0.5,
        ("E" to "E") to 0.0,
    )

    // --- Gana (max 6) : 0 Deva 1 Manushya 2 Rakshasa ------------------------
    internal val GANA_BY_NAKSHATRA = intArrayOf(
        0, 1, 2, 1, 0, 1, 0, 0, 2, 2, 1, 1, 0, 2, 0, 2, 0, 2, 2, 1, 1, 0, 2, 2,
        1, 1, 0,
    )
    private val GANA_MATRIX = arrayOf(
        doubleArrayOf(6.0, 6.0, 1.0),
        doubleArrayOf(5.0, 6.0, 0.0),
        doubleArrayOf(1.0, 0.0, 6.0),
    )
    private val GANA_NAMES = listOf("Deva", "Manushya", "Rakshasa")

    // --- Bhakoot (max 7) -----------------------------------------------------
    private val BHAKOOT_DOSHA_PAIRS = setOf(setOf(2, 12), setOf(5, 9), setOf(6, 8))

    // --- Nadi (max 8) : 0 Aadi 1 Madhya 2 Antya ------------------------------
    internal val NADI_BY_NAKSHATRA = intArrayOf(
        0, 1, 2, 2, 1, 0, 0, 1, 2, 2, 1, 0, 0, 1, 2, 2, 1, 0, 0, 1, 2, 2, 1, 0,
        0, 1, 2,
    )
    private val NADI_NAMES = listOf("Aadi", "Madhya", "Antya")

    private val MANGLIK_HOUSES = setOf(1, 2, 4, 7, 8, 12)

    private fun taraAuspicious(fromNak: Int, toNak: Int): Boolean {
        val count = floorMod(toNak - fromNak, 27) + 1
        return (count % 9) !in BAD_TARA_REMAINDERS
    }

    /** Pure koota computation from the moon positions + mars houses. */
    fun compute(
        groomMoonSign: Int, groomMoonNak: Int, groomMarsHouse: Int,
        brideMoonSign: Int, brideMoonNak: Int, brideMarsHouse: Int,
    ): MatchResult {
        val kootas = mutableListOf<KootaResult>()

        // 1. Varna
        val gv = VARNA_BY_SIGN.getValue(groomMoonSign)
        val bv = VARNA_BY_SIGN.getValue(brideMoonSign)
        kootas += KootaResult("Varna", if (gv >= bv) 1.0 else 0.0, 1.0,
            "groom rank $gv vs bride rank $bv",
            KootaFacts.Varnas(Varna.entries[gv - 1], Varna.entries[bv - 1]))

        // 2. Vashya
        val gg = VASHYA_GROUP_BY_SIGN.getValue(groomMoonSign)
        val bg = VASHYA_GROUP_BY_SIGN.getValue(brideMoonSign)
        kootas += KootaResult("Vashya", VASHYA_MATRIX[gg][bg], 2.0, "groups $gg/$bg",
            KootaFacts.Vashyas(Vashya.entries[gg], Vashya.entries[bg]))

        // 3. Tara
        val taraGb = taraAuspicious(groomMoonNak, brideMoonNak)
        val taraBg = taraAuspicious(brideMoonNak, groomMoonNak)
        val tara = (if (taraGb) 1.5 else 0.0) + (if (taraBg) 1.5 else 0.0)
        kootas += KootaResult("Tara", tara, 3.0, "nakshatra count both ways",
            KootaFacts.Taras(taraGb, taraBg))

        // 4. Yoni
        val gy = YONI_BY_NAKSHATRA[groomMoonNak]
        val by = YONI_BY_NAKSHATRA[brideMoonNak]
        kootas += KootaResult("Yoni", yoniScore(gy, by), 4.0,
            "${YONI_ANIMALS[gy]} / ${YONI_ANIMALS[by]}",
            KootaFacts.Yonis(Yoni.entries[gy], Yoni.entries[by]))

        // 5. Graha Maitri
        val gl = SIGN_LORD[groomMoonSign]
        val bl = SIGN_LORD[brideMoonSign]
        val rel1 = FRIENDSHIP.getValue(gl).getValue(bl)
        val rel2 = FRIENDSHIP.getValue(bl).getValue(gl)
        kootas += KootaResult("Graha Maitri", MAITRI_SCORE.getValue(rel1 to rel2), 5.0,
            "lords $gl($rel1) / $bl($rel2)",
            KootaFacts.Maitri(gl, bl, PlanetRelations.relation(gl, bl), PlanetRelations.relation(bl, gl)))

        // 6. Gana
        val gga = GANA_BY_NAKSHATRA[groomMoonNak]
        val bga = GANA_BY_NAKSHATRA[brideMoonNak]
        kootas += KootaResult("Gana", GANA_MATRIX[gga][bga], 6.0,
            "${GANA_NAMES[gga]} / ${GANA_NAMES[bga]}",
            KootaFacts.Ganas(Gana.entries[gga], Gana.entries[bga]))

        // 7. Bhakoot
        val d1 = floorMod(brideMoonSign - groomMoonSign, 12) + 1
        val d2 = floorMod(groomMoonSign - brideMoonSign, 12) + 1
        val bhScore = if (setOf(d1, d2) in BHAKOOT_DOSHA_PAIRS) 0.0 else 7.0
        val bhDetail = if (bhScore == 0.0) "dosha (axis $d1-$d2)" else "compatible (axis $d1-$d2)"
        kootas += KootaResult("Bhakoot", bhScore, 7.0, bhDetail,
            KootaFacts.Bhakoot(d1, d2, dosha = bhScore == 0.0))

        // 8. Nadi
        val gn = NADI_BY_NAKSHATRA[groomMoonNak]
        val bn = NADI_BY_NAKSHATRA[brideMoonNak]
        val nadiScore = if (gn == bn) 0.0 else 8.0
        val nadiDetail = "${NADI_NAMES[gn]} / ${NADI_NAMES[bn]}" +
            (if (gn == bn) " — Nadi dosha" else "")
        kootas += KootaResult("Nadi", nadiScore, 8.0, nadiDetail,
            KootaFacts.Nadis(Nadi.entries[gn], Nadi.entries[bn], dosha = gn == bn))

        val total = kootas.sumOf { it.score }

        val gMang = groomMarsHouse in MANGLIK_HOUSES
        val bMang = brideMarsHouse in MANGLIK_HOUSES
        val mv = when {
            gMang && bMang -> "Both manglik — dosha cancelled, compatible."
            !gMang && !bMang -> "Neither manglik — no dosha."
            else -> "${if (gMang) "Groom" else "Bride"} manglik, partner not — " +
                "dosha present, remedies advised."
        }
        val mangal = MangalResult(gMang, bMang, groomMarsHouse, brideMarsHouse, mv)

        val band = band(total)
        return MatchResult(total, 36.0, kootas, mangal, verdict(band), band)
    }

    /** Convenience: compute from two full charts (uses Moon + Mars). */
    fun computeMatch(groom: Chart, bride: Chart): MatchResult {
        val gm = groom.planet("Moon")
        val bm = bride.planet("Moon")
        return compute(
            gm.signIndex, gm.nakshatraIndex, groom.planet("Mars").house,
            bm.signIndex, bm.nakshatraIndex, bride.planet("Mars").house,
        )
    }

    private fun band(total: Double): MatchBand = when {
        total < 18 -> MatchBand.NOT_RECOMMENDED
        total < 25 -> MatchBand.AVERAGE
        total < 32 -> MatchBand.GOOD
        else -> MatchBand.EXCELLENT
    }

    private fun verdict(band: MatchBand): String = when (band) {
        MatchBand.NOT_RECOMMENDED -> "Not recommended (below 18)"
        MatchBand.AVERAGE -> "Acceptable / average (18–24)"
        MatchBand.GOOD -> "Good (25–31)"
        MatchBand.EXCELLENT -> "Excellent (32–36)"
    }
}
