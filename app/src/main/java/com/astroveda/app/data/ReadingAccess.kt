package com.astroveda.app.data

/**
 * How much of a reading a user may see. Every topic opens; a premium topic
 * read by a free user is a preview showing only its first
 * [FREE_PREVIEW_SECTIONS] section(s) (plus the score header).
 */
object ReadingAccess {

    const val FREE_PREVIEW_SECTIONS = 1

    /** Number of leading sections shown in full, or null when every section is. */
    fun freeSectionCount(topic: ReadingTopic, isPremium: Boolean): Int? =
        if (topic.isPremium && !isPremium) FREE_PREVIEW_SECTIONS else null

    /** True when [topic] opens as a preview for this user. */
    fun isPreview(topic: ReadingTopic, isPremium: Boolean): Boolean =
        freeSectionCount(topic, isPremium) != null
}
