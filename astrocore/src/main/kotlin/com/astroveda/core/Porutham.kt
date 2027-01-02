package com.astroveda.core

/** The ten Tamil poruthams, in the order they are usually listed. */
enum class Porutham { DINA, GANA, MAHENDRA, STREE_DEERGHA, YONI, RASI, RASI_ADHIPATI, VASYA, RAJJU, VEDHA }

enum class PoruthamGrade { MATCH, PARTIAL, NO }

enum class Rajju { PADA, KATI, NABHI, KANTA, SIRO }

data class PoruthamResult(
    val grades: Map<Porutham, PoruthamGrade>,
    val brideRajju: Rajju,
    val groomRajju: Rajju,
) {
    val matches: Int get() = grades.values.count { it == PoruthamGrade.MATCH }
    val partials: Int get() = grades.values.count { it == PoruthamGrade.PARTIAL }

    /** Rajju or Vedha failing is traditionally a bar on its own, whatever the count. */
    val blocked: Boolean get() = grades[Porutham.RAJJU] == PoruthamGrade.NO || grades[Porutham.VEDHA] == PoruthamGrade.NO
}

/**
 * Tamil 10-porutham from the bride's and groom's Moon nakshatra and sign. Star and rasi counts run
 * from the bride's to the groom's, inclusive. Gana, yoni and the planetary friendships share
 * [GunaMilan]'s tables; the golden test checks every nakshatra/sign pair against engine/kundli/porutham.py.
 */
object PoruthamMatch {

    private val SAME_STAR_GOOD = setOf(3, 5, 9, 12, 15, 21, 26)
    private val MAHENDRA = setOf(4, 7, 10, 13, 16, 19, 22, 25)
    private val YONI_ENEMIES = setOf(setOf(0, 8), setOf(1, 13), setOf(2, 11), setOf(3, 12), setOf(4, 10), setOf(5, 6), setOf(7, 9))

    private val VASYA = mapOf(
        0 to setOf(4, 7), 1 to setOf(3, 6), 2 to setOf(5), 3 to setOf(7, 8),
        4 to setOf(9), 5 to setOf(1, 11), 6 to setOf(9), 7 to setOf(3, 5),
        8 to setOf(11), 9 to setOf(10), 10 to setOf(11), 11 to setOf(9),
    )

    private val SIGN_LORD = listOf(
        "Mars", "Venus", "Mercury", "Moon", "Sun", "Mercury",
        "Venus", "Mars", "Jupiter", "Saturn", "Saturn", "Jupiter",
    )

    internal val RAJJU_BY_NAKSHATRA: List<Rajju> = List(27) { n -> Rajju.entries[minOf(n % 9, 8 - n % 9)] }

    private val VEDHA = setOf(
        setOf(0, 17), setOf(1, 16), setOf(2, 15), setOf(3, 14), setOf(5, 21), setOf(6, 20),
        setOf(7, 19), setOf(8, 18), setOf(9, 26), setOf(10, 25), setOf(11, 24), setOf(12, 23),
        setOf(4, 13), setOf(4, 22), setOf(13, 22),
    )

    private fun count(from: Int, to: Int, n: Int) = Math.floorMod(to - from, n) + 1

    /** The one or two signs the Moon can be in while it is in [nakshatra]. */
    fun signsOf(nakshatra: Int): List<Int> = ((nakshatra * 40) / 90..((nakshatra + 1) * 40 - 1) / 90).toList()

    fun compute(brideNak: Int, brideSign: Int, groomNak: Int, groomSign: Int): PoruthamResult {
        val c = count(brideNak, groomNak, 27)
        val d = count(brideSign, groomSign, 12)
        val grades = linkedMapOf<Porutham, PoruthamGrade>()

        grades[Porutham.DINA] = when {
            c == 1 -> if (brideNak in SAME_STAR_GOOD) PoruthamGrade.MATCH else PoruthamGrade.PARTIAL
            c % 9 in setOf(0, 2, 4, 6, 8) -> PoruthamGrade.MATCH
            else -> PoruthamGrade.NO
        }

        val bg = GunaMilan.GANA_BY_NAKSHATRA[brideNak]
        val gg = GunaMilan.GANA_BY_NAKSHATRA[groomNak]
        grades[Porutham.GANA] = when {
            bg == gg -> PoruthamGrade.MATCH
            bg == 2 || gg == 2 -> PoruthamGrade.NO
            bg == 0 -> PoruthamGrade.MATCH
            else -> PoruthamGrade.PARTIAL
        }

        grades[Porutham.MAHENDRA] = if (c in MAHENDRA) PoruthamGrade.MATCH else PoruthamGrade.NO

        grades[Porutham.STREE_DEERGHA] = when {
            c > 13 -> PoruthamGrade.MATCH
            c >= 8 -> PoruthamGrade.PARTIAL
            else -> PoruthamGrade.NO
        }

        val yonis = setOf(GunaMilan.YONI_BY_NAKSHATRA[brideNak], GunaMilan.YONI_BY_NAKSHATRA[groomNak])
        grades[Porutham.YONI] = if (yonis in YONI_ENEMIES) PoruthamGrade.NO else PoruthamGrade.MATCH

        grades[Porutham.RASI] = if (d == 1 || d == 7 || d in 9..11) PoruthamGrade.MATCH else PoruthamGrade.NO

        val bl = SIGN_LORD[brideSign]
        val gl = SIGN_LORD[groomSign]
        val views = listOf(GunaMilan.FRIENDSHIP.getValue(bl).getValue(gl), GunaMilan.FRIENDSHIP.getValue(gl).getValue(bl))
        grades[Porutham.RASI_ADHIPATI] = when {
            bl == gl -> PoruthamGrade.MATCH
            "E" in views -> PoruthamGrade.NO
            "F" in views -> PoruthamGrade.MATCH
            else -> PoruthamGrade.PARTIAL
        }

        grades[Porutham.VASYA] =
            if (brideSign == groomSign || groomSign in VASYA.getValue(brideSign) || brideSign in VASYA.getValue(groomSign)) {
                PoruthamGrade.MATCH
            } else {
                PoruthamGrade.NO
            }

        val br = RAJJU_BY_NAKSHATRA[brideNak]
        val gr = RAJJU_BY_NAKSHATRA[groomNak]
        grades[Porutham.RAJJU] = if (br == gr) PoruthamGrade.NO else PoruthamGrade.MATCH

        grades[Porutham.VEDHA] = if (setOf(brideNak, groomNak) in VEDHA) PoruthamGrade.NO else PoruthamGrade.MATCH

        return PoruthamResult(grades, br, gr)
    }

    fun computeMatch(groom: Chart, bride: Chart): PoruthamResult {
        val gm = groom.planet("Moon")
        val bm = bride.planet("Moon")
        return compute(bm.nakshatraIndex, bm.signIndex, gm.nakshatraIndex, gm.signIndex)
    }
}
