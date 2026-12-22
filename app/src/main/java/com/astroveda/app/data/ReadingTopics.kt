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
 * @param id         Stable identifier passed to the interpretation engine
 *                   ([com.astroveda.core.VedicInterpreter.interpret]).
 * @param group      UI grouping — Horoscope, Life, or Highlights.
 * @param isPremium  Whether this topic is behind the Pushya Premium paywall.
 *                   TODAY, WEEK and PERSONALITY stay free (the daily-habit
 *                   hooks + the one baseline life reading). Single source of truth
 *                   for the gating decision used across every surface.
 */
enum class ReadingTopic(
    val id: String,
    val group: ReadingGroup,
    val isPremium: Boolean,
) {
    // -- Horoscope group ------------------------------------------------------
    TODAY("today", ReadingGroup.HOROSCOPE, isPremium = false),
    WEEK("week", ReadingGroup.HOROSCOPE, isPremium = false),
    MONTH("month", ReadingGroup.HOROSCOPE, isPremium = false),
    YEAR("year", ReadingGroup.HOROSCOPE, isPremium = false),

    // -- Life group -----------------------------------------------------------
    PERSONALITY("personality", ReadingGroup.LIFE, isPremium = false),
    CAREER("career", ReadingGroup.LIFE, isPremium = false),
    LOVE("love", ReadingGroup.LIFE, isPremium = false),
    MARRIAGE("marriage", ReadingGroup.LIFE, isPremium = false),
    WEALTH("wealth", ReadingGroup.LIFE, isPremium = false),
    HEALTH("health", ReadingGroup.LIFE, isPremium = false),
    FAMILY("family", ReadingGroup.LIFE, isPremium = false),
    EDUCATION("education", ReadingGroup.LIFE, isPremium = false),
    REMEDIES("remedies", ReadingGroup.LIFE, isPremium = false),

    // -- Highlights group -----------------------------------------------------
    DASHA("dasha", ReadingGroup.HIGHLIGHTS, isPremium = false),
    SADE_SATI("sade_sati", ReadingGroup.HIGHLIGHTS, isPremium = false),
    MANGAL_DOSHA("mangal_dosha", ReadingGroup.HIGHLIGHTS, isPremium = false);

    /** Short label in the app language, shown on cards and the detail screen. */
    val title: String get() = ReadingTopicText.forLanguage(AstroSettings.language).titles.getValue(this)

    /** One-sentence teaser in the app language, shown beneath the title. */
    val blurb: String get() = ReadingTopicText.forLanguage(AstroSettings.language).blurbs.getValue(this)
}
