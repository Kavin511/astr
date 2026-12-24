package com.astroveda.app.ui.share

import com.astroveda.app.ui.reveal.PLAY_LINK

/** Plain-text summary of today's Panchang for the system share sheet. */
internal object TodayShareText {

    /**
     * [details] are label to value; entries whose value is null or blank are left out.
     * [footer] is the localized closing line with a {link} placeholder for the Play link.
     */
    fun format(
        date: String,
        details: List<Pair<String, String?>>,
        vrats: List<String>,
        footer: String,
    ): String = buildString {
        append(date)
        details.forEach { (label, value) ->
            if (!value.isNullOrBlank()) append('\n').append(label).append(": ").append(value)
        }
        val names = vrats.filter { it.isNotBlank() }
        if (names.isNotEmpty()) append('\n').append(names.joinToString(", "))
        append("\n\n").append(footer.replace("{link}", PLAY_LINK))
    }
}
