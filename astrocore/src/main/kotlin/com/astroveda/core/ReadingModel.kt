package com.astroveda.core

/** The life areas a reading can score. */
enum class LifeArea { OVERALL, LOVE, CAREER, HEALTH, MONEY }

/** Verbal band for a 0..100 score: favourable ≥70, mixed 45..69, careful <45. */
enum class Band {
    FAVOURABLE, MIXED, CAREFUL;

    companion object {
        fun of(score: Int): Band = when {
            score >= 70 -> FAVOURABLE
            score >= 45 -> MIXED
            else -> CAREFUL
        }
    }
}

/** A scored life area with its one-line, chart-grounded reason. */
data class AreaScore(
    val area: LifeArea,
    val score: Int,
    val band: Band = Band.of(score),
    val why: String,
)

/**
 * Lucky elements. [colourKey] is a [LuckyRules.COLOUR_KEYS] entry, [number] is
 * 1..9 and [weekday] is 0 = Sunday … 6 = Saturday.
 */
data class Lucky(val colourKey: String, val number: Int, val weekday: Int)

/**
 * A labelled block within a reading — a heading plus its body paragraphs. A
 * life-area section also carries its [area], [score] and one-line [why].
 */
data class Section(
    val heading: String,
    val paragraphs: List<String>,
    val area: LifeArea? = null,
    val score: Int? = null,
    val why: String? = null,
)

/**
 * A full reading, composed of labelled [Section]s (Overview, Strengths,
 * Challenges, Timing, Guidance…). [paragraphs] and [text] flatten the
 * sections so existing callers (share, TTS, tests) keep working.
 */
data class Reading(
    val title: String,
    val sections: List<Section>,
    val scores: List<AreaScore> = emptyList(),
    val lucky: Lucky? = null,
) {
    /** Every body paragraph across all sections (headings excluded). */
    val paragraphs: List<String> get() = sections.flatMap { it.paragraphs }

    /** Plain-text rendering incl. headings — used for TTS and sharing. */
    fun text(): String = sections.joinToString("\n\n") { s ->
        val body = s.paragraphs.joinToString("\n\n")
        if (s.heading.isBlank()) body else "${s.heading}\n\n$body"
    }
}
