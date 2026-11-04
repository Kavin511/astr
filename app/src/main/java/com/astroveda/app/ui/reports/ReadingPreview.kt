package com.astroveda.app.ui.reports

import com.astroveda.core.Reading
import com.astroveda.core.Section

/**
 * Splits a reading by [com.astroveda.app.data.ReadingAccess.freeSectionCount]:
 * a null count shows every section, otherwise only the leading ones are free.
 */
internal object ReadingPreview {

    fun freeSections(reading: Reading, freeCount: Int?): List<Section> =
        if (freeCount == null) reading.sections else reading.sections.take(freeCount)

    fun lockedSections(reading: Reading, freeCount: Int?): List<Section> =
        if (freeCount == null) emptyList() else reading.sections.drop(freeCount)

    /** The text Listen and Share may use: headings and paragraphs of the free sections only. */
    fun visibleText(reading: Reading, freeCount: Int?): String =
        reading.copy(sections = freeSections(reading, freeCount)).text()
}
