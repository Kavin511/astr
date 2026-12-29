package com.astroveda.app.ui.share

import com.astroveda.app.ui.match.PoruthamStrings
import com.astroveda.app.ui.reveal.PLAY_LINK

/** Plain-text summary of a marriage match for the system share sheet. */
internal object MatchShareText {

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
