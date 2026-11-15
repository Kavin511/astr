package com.astroveda.app.data

/**
 * How much of a reading a user may see. Every topic opens; a premium topic
 * read by a free user is a preview showing only its first
 * [FREE_PREVIEW_SECTIONS] sections (plus the score header), or
 * [SHORT_PREVIEW_SECTIONS] for the two-section readings in [shortReadings].
 */
object ReadingAccess {

    const val FREE_PREVIEW_SECTIONS = 2
    const val SHORT_PREVIEW_SECTIONS = 1

    private val shortReadings = setOf(
        ReadingTopic.REMEDIES,
        ReadingTopic.DASHA,
        ReadingTopic.SADE_SATI,
        ReadingTopic.MANGAL_DOSHA,
    )

    /** Number of leading sections shown in full, or null when every section is. */
    fun freeSectionCount(topic: ReadingTopic, isPremium: Boolean): Int? = when {
        !topic.isPremium || isPremium -> null
        topic in shortReadings -> SHORT_PREVIEW_SECTIONS
        else -> FREE_PREVIEW_SECTIONS
    }

    /** True when [topic] opens as a preview for this user. */
    fun isPreview(topic: ReadingTopic, isPremium: Boolean): Boolean =
        freeSectionCount(topic, isPremium) != null
}
