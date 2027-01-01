package com.astroveda.app.ui.reports

import com.astroveda.core.DailyLucky
import com.astroveda.core.Lucky

/** What a reading's lucky card shows; [weekday] is null for a single day's elements. */
internal data class LuckyElements(val title: String, val colourKey: String, val number: Int, val weekday: Int?) {
    companion object {
        /** The [day]'s elements when known, as on the Today home, else the lifelong [natal] ones. */
        fun of(natal: Lucky?, day: DailyLucky?, lifelongTitle: String, todayTitle: String): LuckyElements? =
            if (day != null) {
                LuckyElements(todayTitle, day.colourKey, day.number, null)
            } else {
                natal?.let { LuckyElements(lifelongTitle, it.colourKey, it.number, it.weekday) }
            }
    }
}
