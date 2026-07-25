package com.astroveda.app.data

/** High-level grouping shown in the readings/predictions UI. */
enum class ReadingGroup {
    HOROSCOPE,
    LIFE,
    HIGHLIGHTS,
}

/**
 * Every reading/prediction topic available in AstroVeda.
 *
 * @param id     Stable identifier passed to the interpretation engine
 *               ([com.astroveda.core.VedicInterpreter.interpret]).
 * @param title  Short label shown on cards and the detail screen.
 * @param blurb  One-sentence teaser shown beneath the title.
 * @param group  UI grouping — Horoscope, Life, or Highlights.
 */
enum class ReadingTopic(
    val id: String,
    val title: String,
    val blurb: String,
    val group: ReadingGroup,
) {
    // -- Horoscope group ------------------------------------------------------
    TODAY("today", "Today", "What the stars have in store for you right now.", ReadingGroup.HOROSCOPE),
    WEEK("week", "This Week", "Themes, opportunities, and advice for the days ahead.", ReadingGroup.HOROSCOPE),
    MONTH("month", "This Month", "The bigger picture — energy, focus areas, and timing this month.", ReadingGroup.HOROSCOPE),
    YEAR("year", "This Year", "Your annual cosmic overview — growth areas and key turning points.", ReadingGroup.HOROSCOPE),

    // -- Life group -----------------------------------------------------------
    PERSONALITY("personality", "Personality", "Discover your natural strengths, temperament, and inner drives.", ReadingGroup.LIFE),
    CAREER("career", "Career", "Your professional path, ambitions, and best strategies for success.", ReadingGroup.LIFE),
    LOVE("love", "Love", "Romantic tendencies, emotional patterns, and relationship energy.", ReadingGroup.LIFE),
    MARRIAGE("marriage", "Marriage", "Partnership potential, timing indicators, and marital harmony.", ReadingGroup.LIFE),
    WEALTH("wealth", "Wealth", "Your relationship with money, abundance patterns, and financial timing.", ReadingGroup.LIFE),
    HEALTH("health", "Health", "Vitality, areas needing care, and supportive lifestyle rhythms.", ReadingGroup.LIFE),
    FAMILY("family", "Family", "Home life, bonds with loved ones, and your roots.", ReadingGroup.LIFE),
    EDUCATION("education", "Education", "Learning style, intellectual gifts, and academic or creative potential.", ReadingGroup.LIFE),
    REMEDIES("remedies", "Remedies", "Practical Vedic suggestions to balance challenging planetary energies.", ReadingGroup.LIFE),

    // -- Highlights group -----------------------------------------------------
    DASHA("dasha", "Dasha Period", "Your current planetary chapter and what it means for your life journey.", ReadingGroup.HIGHLIGHTS),
    SADE_SATI("sade_sati", "Sade Sati", "Saturn's 7.5-year transit and how to navigate its transformative energy.", ReadingGroup.HIGHLIGHTS),
    MANGAL_DOSHA("mangal_dosha", "Mangal Dosha", "Mars placement in your chart and what it means for relationships and drive.", ReadingGroup.HIGHLIGHTS),
}
