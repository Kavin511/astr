package com.astroveda.app.data.ask

/** A group of Ask questions, shown as one chip row entry. */
enum class AskTopic { DAY, CAREER, MONEY, LOVE, MARRIAGE, FAMILY, STUDIES, DASHA, PLANETS, SELF, WELLBEING }

/** A piece of the chart that a question needs; [AskFacts] turns each into one or more lines. */
enum class Fact {
    TODAY_SCORE, MOON_TRANSIT,
    HOUSE_1, HOUSE_2, HOUSE_4, HOUSE_5, HOUSE_7, HOUSE_10, HOUSE_11,
    VENUS, MERCURY, JUPITER_NATAL, SUN,
    SATURN_TRANSIT, JUPITER_TRANSIT, SADE_SATI,
    DASHA_LORDS_PLACED, NEXT_ANTAR, YOGAS,
    SCORE_CAREER, SCORE_LOVE, SCORE_MONEY, SCORE_HEALTH,
}

/**
 * One fixed question. Users pick questions instead of typing, so nothing they write can reach
 * the model; [facts] is the only chart data sent with it, on top of the basics every request
 * carries (lagna, Moon, running dasha).
 */
data class AskQuestion(val id: String, val topic: AskTopic, val facts: Set<Fact>)

object AskCatalog {

    val QUESTIONS: List<AskQuestion> = listOf(
        q("day_focus", AskTopic.DAY, Fact.TODAY_SCORE, Fact.MOON_TRANSIT),
        q("day_start_new", AskTopic.DAY, Fact.TODAY_SCORE, Fact.MOON_TRANSIT, Fact.JUPITER_TRANSIT),
        q("career_year", AskTopic.CAREER, Fact.HOUSE_10, Fact.SATURN_TRANSIT, Fact.JUPITER_TRANSIT, Fact.SCORE_CAREER),
        q("career_change", AskTopic.CAREER, Fact.HOUSE_10, Fact.NEXT_ANTAR, Fact.SATURN_TRANSIT, Fact.SCORE_CAREER),
        q("career_fit", AskTopic.CAREER, Fact.HOUSE_10, Fact.HOUSE_1, Fact.MERCURY, Fact.SUN),
        q("money_month", AskTopic.MONEY, Fact.HOUSE_2, Fact.HOUSE_11, Fact.JUPITER_TRANSIT, Fact.SCORE_MONEY),
        q("money_grow", AskTopic.MONEY, Fact.HOUSE_2, Fact.HOUSE_11, Fact.JUPITER_NATAL),
        q("love_month", AskTopic.LOVE, Fact.HOUSE_5, Fact.VENUS, Fact.SCORE_LOVE),
        q("love_partner", AskTopic.LOVE, Fact.HOUSE_7, Fact.VENUS),
        q("marriage_timing", AskTopic.MARRIAGE, Fact.HOUSE_7, Fact.VENUS, Fact.JUPITER_TRANSIT, Fact.NEXT_ANTAR),
        q("marriage_harmony", AskTopic.MARRIAGE, Fact.HOUSE_7, Fact.VENUS, Fact.SCORE_LOVE),
        q("family_home", AskTopic.FAMILY, Fact.HOUSE_4, Fact.SATURN_TRANSIT),
        q("studies_time", AskTopic.STUDIES, Fact.HOUSE_4, Fact.HOUSE_5, Fact.MERCURY, Fact.JUPITER_TRANSIT),
        q("dasha_now", AskTopic.DASHA, Fact.DASHA_LORDS_PLACED),
        q("dasha_next", AskTopic.DASHA, Fact.DASHA_LORDS_PLACED, Fact.NEXT_ANTAR),
        q("saturn_now", AskTopic.PLANETS, Fact.SATURN_TRANSIT, Fact.SADE_SATI),
        q("jupiter_now", AskTopic.PLANETS, Fact.JUPITER_TRANSIT, Fact.JUPITER_NATAL),
        q("self_strengths", AskTopic.SELF, Fact.HOUSE_1, Fact.SUN, Fact.YOGAS),
        q("self_grow", AskTopic.SELF, Fact.HOUSE_1, Fact.SATURN_TRANSIT),
        q("energy_month", AskTopic.WELLBEING, Fact.HOUSE_1, Fact.SUN, Fact.SCORE_HEALTH),
    )

    private val byId = QUESTIONS.associateBy { it.id }

    fun find(id: String): AskQuestion? = byId[id]

    fun forTopic(topic: AskTopic): List<AskQuestion> = QUESTIONS.filter { it.topic == topic }

    private fun q(id: String, topic: AskTopic, vararg facts: Fact) = AskQuestion(id, topic, facts.toSet())
}
