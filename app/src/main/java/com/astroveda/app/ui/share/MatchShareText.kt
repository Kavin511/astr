package com.astroveda.app.ui.share

import com.astroveda.app.ui.l10n.AppFormat
import com.astroveda.app.ui.match.MatchStrings
import com.astroveda.app.ui.match.PoruthamStrings
import com.astroveda.core.MatchResult
import com.astroveda.core.Porutham
import com.astroveda.core.PoruthamGrade
import com.astroveda.core.PoruthamResult
import com.astroveda.app.ui.reveal.PLAY_LINK

internal data class MatchCardContent(
    val title: String,
    val sides: String,
    val guna: String,
    val verdict: String,
    val poruthamCount: String?,
    val poruthamRows: List<Pair<String, String>>,
)

/** Plain-text summary of a marriage match for the system share sheet. */
internal object MatchShareText {

    fun card(
        title: String,
        t: MatchStrings,
        p: PoruthamStrings,
        m: MatchResult,
        porutham: PoruthamResult?,
    ): MatchCardContent = MatchCardContent(
        title = title,
        sides = "${t.groom} & ${t.bride}",
        guna = "${AppFormat.decimal(m.total, 1)} " + t.outOf.replace("{max}", AppFormat.decimal(m.maximum, 0)),
        verdict = t.bands.getValue(m.band),
        poruthamCount = porutham?.let { poruthamLine(p, it.matches, it.partials) },
        poruthamRows = porutham?.let { r ->
            Porutham.entries.map { k ->
                val grade = r.grades.getValue(k)
                val mark = when (grade) {
                    PoruthamGrade.MATCH -> "✓"
                    PoruthamGrade.PARTIAL -> "~"
                    PoruthamGrade.NO -> "✗"
                }
                p.names[k.ordinal] to "$mark ${p.grades[grade.ordinal]}"
            }
        }.orEmpty(),
    )

    fun poruthamLine(p: PoruthamStrings, matches: Int, partials: Int): String =
        "${p.title}: " + p.count.replace("{n}", matches.toString()) +
            (if (partials > 0) " · " + p.partly.replace("{n}", partials.toString()) else "")

    /**
     * [lines] are the summary lines in order; blank ones are left out.
     * [footer] is the localized closing line with a {link} placeholder for the Play link.
     */
    fun format(title: String, lines: List<String>, footer: String): String = buildString {
        append(title)
        lines.filter { it.isNotBlank() }.forEach { append('\n').append(it) }
        append("\n\n").append(footer.replace("{link}", PLAY_LINK))
    }
}
