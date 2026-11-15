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
    MONTH("month", ReadingGroup.HOROSCOPE, isPremium = true),
    YEAR("year", ReadingGroup.HOROSCOPE, isPremium = true),

    // -- Life group -----------------------------------------------------------
    PERSONALITY("personality", ReadingGroup.LIFE, isPremium = false),
    CAREER("career", ReadingGroup.LIFE, isPremium = true),
    LOVE("love", ReadingGroup.LIFE, isPremium = true),
    MARRIAGE("marriage", ReadingGroup.LIFE, isPremium = true),
    WEALTH("wealth", ReadingGroup.LIFE, isPremium = true),
    HEALTH("health", ReadingGroup.LIFE, isPremium = true),
    FAMILY("family", ReadingGroup.LIFE, isPremium = true),
    EDUCATION("education", ReadingGroup.LIFE, isPremium = true),
    REMEDIES("remedies", ReadingGroup.LIFE, isPremium = true),

    // -- Highlights group -----------------------------------------------------
    DASHA("dasha", ReadingGroup.HIGHLIGHTS, isPremium = true),
    SADE_SATI("sade_sati", ReadingGroup.HIGHLIGHTS, isPremium = true),
    MANGAL_DOSHA("mangal_dosha", ReadingGroup.HIGHLIGHTS, isPremium = true);

    /** Short label in the app language, shown on cards and the detail screen. */
    val title: String get() = ReadingTopicText.forLanguage(AstroSettings.language).titles.getValue(this)

    /** One-sentence teaser in the app language, shown beneath the title. */
    val blurb: String get() = ReadingTopicText.forLanguage(AstroSettings.language).blurbs.getValue(this)
}
