package com.astroveda.app.data.ask

import com.astroveda.core.AreaScore
import com.astroveda.core.AstroConstants
import com.astroveda.core.Chart
import com.astroveda.core.ChartInsights
import com.astroveda.core.LifeArea
import com.astroveda.core.Placement
import com.astroveda.core.VedicInterpreter
import com.astroveda.core.VimshottariDasha
import com.astroveda.core.Yogas
import java.time.Instant

/**
 * Everything the facts builder may read. [todayScores] and [monthScores] come from the
 * reading engine; only their bands are sent, so a free user's answer can't restate the
 * locked reasons of a premium reading.
 */
data class AskContext(
    val chart: Chart,
    val now: Instant,
    val transit: VedicInterpreter.TransitContext?,
    val todayScores: List<AreaScore>,
    val monthScores: List<AreaScore>,
)

/**
 * Builds the chart facts sent with one question: computed on the phone, worded for the
 * model, and limited to what the question needs. Never includes the person's name, birth
 * date, time or place; dasha dates are given as years only.
 */
object AskFacts {

    fun build(ctx: AskContext, question: AskQuestion): String = buildList {
        addAll(basics(ctx))
        question.facts.sortedBy { it.ordinal }.forEach { addAll(lines(ctx, it)) }
    }.joinToString("\n")

    private fun basics(ctx: AskContext): List<String> {
        val c = ctx.chart
        val asc = c.ascendant
        val lagnaLord = ChartInsights.signLord(asc.signIndex)
        val moon = c.planet("Moon")
        return listOfNotNull(
            "Ascendant (lagna): ${asc.signEn}, ${asc.nakshatra} nakshatra; lagna lord $lagnaLord ${placed(c.planet(lagnaLord))}.",
            "Moon sign: ${moon.signEn}, ${moon.nakshatra} nakshatra, house ${moon.house}.",
            dashaNow(ctx)?.let { (maha, antar) ->
                "Running period: ${maha.lord} mahadasha until ${year(maha.endDate)}" +
                    (antar?.let { ", ${it.lord} antardasha until ${year(it.endDate)}" } ?: "") + "."
            },
        )
    }

    private fun lines(ctx: AskContext, fact: Fact): List<String> {
        val c = ctx.chart
        return when (fact) {
            Fact.TODAY_SCORE -> listOfNotNull(band(ctx.todayScores, LifeArea.OVERALL)?.let { "Today's overall outlook: $it." })
            Fact.MOON_TRANSIT -> listOfNotNull(transitLine(ctx, "Moon") { it.moonSignIndex })
            Fact.HOUSE_1 -> listOf(house(c, 1, "self, body, outlook"))
            Fact.HOUSE_2 -> listOf(house(c, 2, "savings, family wealth, speech"))
            Fact.HOUSE_4 -> listOf(house(c, 4, "home, mother, inner peace, basic education"))
            Fact.HOUSE_5 -> listOf(house(c, 5, "romance, children, learning, creativity"))
            Fact.HOUSE_7 -> listOf(house(c, 7, "marriage, partnerships"))
            Fact.HOUSE_10 -> listOf(house(c, 10, "career, status, work"))
            Fact.HOUSE_11 -> listOf(house(c, 11, "income, gains, friends"))
            Fact.VENUS -> listOf("Venus ${placed(c.planet("Venus"))}.")
            Fact.MERCURY -> listOf("Mercury ${placed(c.planet("Mercury"))}.")
            Fact.JUPITER_NATAL -> listOf("Jupiter in the birth chart ${placed(c.planet("Jupiter"))}.")
            Fact.SUN -> listOf("Sun ${placed(c.planet("Sun"))}.")
            Fact.SATURN_TRANSIT -> listOfNotNull(transitLine(ctx, "Saturn") { it.saturnSignIndex })
            Fact.JUPITER_TRANSIT -> listOfNotNull(transitLine(ctx, "Jupiter") { it.jupiterSignIndex })
            Fact.SADE_SATI -> listOfNotNull(sadeSati(ctx))
            Fact.DASHA_LORDS_PLACED -> dashaNow(ctx)?.let { (maha, antar) ->
                listOfNotNull(
                    "Mahadasha lord ${maha.lord} ${placed(c.planet(maha.lord))}.",
                    antar?.let { "Antardasha lord ${it.lord} ${placed(c.planet(it.lord))}." },
                )
            }.orEmpty()
            Fact.NEXT_ANTAR -> listOfNotNull(nextAntar(ctx))
            Fact.YOGAS -> listOf(
                Yogas.detect(c).map { it.key }.distinct().let { keys ->
                    if (keys.isEmpty()) "No major classical yogas detected." else "Yogas present: ${keys.joinToString(", ")}."
                },
            )
            Fact.SCORE_CAREER -> listOfNotNull(band(ctx.monthScores, LifeArea.CAREER)?.let { "This month's career outlook: $it." })
            Fact.SCORE_LOVE -> listOfNotNull(band(ctx.monthScores, LifeArea.LOVE)?.let { "This month's love outlook: $it." })
            Fact.SCORE_MONEY -> listOfNotNull(band(ctx.monthScores, LifeArea.MONEY)?.let { "This month's money outlook: $it." })
            Fact.SCORE_HEALTH -> listOfNotNull(band(ctx.monthScores, LifeArea.HEALTH)?.let { "This month's energy outlook: $it." })
        }
    }

    private fun placed(p: Placement): String =
        "in ${p.signEn}, house ${p.house}" + if (p.retrograde) " (retrograde)" else ""

    private fun house(c: Chart, n: Int, meaning: String): String {
        val sign = AstroConstants.SIGNS_EN[ChartInsights.houseSign(c, n)]
        val lord = ChartInsights.houseLord(c, n)
        val occupants = ChartInsights.planetsInHouse(c, n).map { it.name }
        return "House $n ($meaning): $sign; its lord $lord ${placed(c.planet(lord))}; " +
            (if (occupants.isEmpty()) "no planets in it." else "planets in it: ${occupants.joinToString(", ")}.")
    }

    private fun transitLine(
        ctx: AskContext,
        planet: String,
        sign: (VedicInterpreter.TransitContext) -> Int,
    ): String? {
        val t = ctx.transit ?: return null
        val s = sign(t)
        val fromMoon = houseFrom(ctx.chart.planet("Moon").signIndex, s)
        val fromLagna = houseFrom(ctx.chart.ascendant.signIndex, s)
        return "$planet now transits ${AstroConstants.SIGNS_EN[s]}: house $fromMoon from the Moon, house $fromLagna from the lagna."
    }

    private fun sadeSati(ctx: AskContext): String? {
        val t = ctx.transit ?: return null
        return when (houseFrom(ctx.chart.planet("Moon").signIndex, t.saturnSignIndex)) {
            12 -> "Sade Sati: rising phase now."
            1 -> "Sade Sati: peak phase now."
            2 -> "Sade Sati: setting phase now."
            else -> "Sade Sati: not running now."
        }
    }

    private fun dashaNow(ctx: AskContext) = runCatching {
        VimshottariDasha.compute(ctx.chart, ctx.now).current?.let { cur ->
            val nowIso = ctx.now.toString()
            cur.maha to cur.antarDashas.firstOrNull { nowIso >= it.startDate && nowIso < it.endDate }
        }
    }.getOrNull()

    private fun nextAntar(ctx: AskContext): String? = runCatching {
        val nowIso = ctx.now.toString()
        val dasha = VimshottariDasha.compute(ctx.chart, ctx.now)
        val cur = dasha.current ?: return null
        val inMaha = cur.antarDashas.firstOrNull { it.startDate > nowIso }
        val next = inMaha ?: dasha.mahaDashas.firstOrNull { it.startDate > nowIso }
            ?.let { VimshottariDasha.antarsOf(it).firstOrNull() }
        next?.let { "Next antardasha: ${it.lord}, from ${year(it.startDate)}." }
    }.getOrNull()

    private fun band(scores: List<AreaScore>, area: LifeArea): String? =
        scores.firstOrNull { it.area == area }?.band?.name?.lowercase()

    private fun houseFrom(fromSign: Int, sign: Int): Int = ((sign - fromSign + 12) % 12) + 1

    private fun year(iso: String): String = iso.take(4)
}
