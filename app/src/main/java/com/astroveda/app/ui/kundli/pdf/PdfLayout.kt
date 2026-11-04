package com.astroveda.app.ui.kundli.pdf

/** A chart embedded in the PDF as a captured bitmap. */
enum class PdfChart { RASI, NAVAMSA }

/** PDF content, independent of how it is measured and drawn. */
sealed interface PdfBlock {
    data class Brand(val text: String) : PdfBlock
    data class Title(val text: String) : PdfBlock
    data class Subtitle(val text: String) : PdfBlock
    data class Heading(val text: String) : PdfBlock
    data class SubHeading(val text: String) : PdfBlock
    data class Paragraph(val text: String, val muted: Boolean = false) : PdfBlock
    data class Fields(val rows: List<Pair<String, String>>) : PdfBlock
    data class Table(
        val header: List<String>,
        val weights: List<Float>,
        val rows: List<List<String>>,
        val highlight: Set<Int> = emptySet(),
    ) : PdfBlock
    data class Image(val chart: PdfChart) : PdfBlock
    data object PageBreak : PdfBlock
}

/**
 * A measured block as the paginator sees it: [rows] may be split across pages
 * between rows, [header] is repeated above every part, [spaceBefore] is dropped
 * at the top of a page, and a [keepWithNext] block never ends a page alone.
 */
data class Measure(
    val rows: List<Float>,
    val header: Float = 0f,
    val spaceBefore: Float = 0f,
    val keepWithNext: Boolean = false,
    val newPage: Boolean = false,
)

/** Rows [from] until [until] of block [block], header included, drawn from [top] of the content area. */
data class Slice(val block: Int, val from: Int, val until: Int, val top: Float)

object PdfPaginator {

    /** Packs [blocks] into pages of [pageHeight]; returns at least one (possibly empty) page. */
    fun paginate(blocks: List<Measure>, pageHeight: Float): List<List<Slice>> {
        require(pageHeight > 0f)
        val pages = mutableListOf(mutableListOf<Slice>())
        var y = 0f
        fun breakPage() {
            pages += mutableListOf<Slice>()
            y = 0f
        }

        var pendingNewPage = false
        blocks.forEachIndexed { index, block ->
            if (block.rows.isEmpty()) {
                pendingNewPage = pendingNewPage || block.newPage
                return@forEachIndexed
            }
            if ((block.newPage || pendingNewPage) && pages.last().isNotEmpty()) breakPage()
            pendingNewPage = false
            if (block.keepWithNext && pages.last().isNotEmpty()) {
                val whole = block.spaceBefore + block.header + block.rows.sum()
                if (y + whole + leadAfter(blocks, index + 1) > pageHeight) breakPage()
            }
            var row = 0
            while (row < block.rows.size) {
                val gap = if (pages.last().isEmpty()) 0f else block.spaceBefore
                var until = row
                var height = block.header
                while (until < block.rows.size && y + gap + height + block.rows[until] <= pageHeight) {
                    height += block.rows[until]
                    until++
                }
                if (until == row) {
                    if (pages.last().isNotEmpty()) {
                        breakPage()
                        continue
                    }
                    height += block.rows[row]
                    until = row + 1
                }
                pages.last() += Slice(index, row, until, y + gap)
                y += gap + height
                row = until
                if (row < block.rows.size) breakPage()
            }
        }
        return pages
    }

    /** Height of the keep-with-next run starting at [from] plus the first row of the block that ends it. */
    private fun leadAfter(blocks: List<Measure>, from: Int): Float {
        var lead = 0f
        for (next in blocks.drop(from)) {
            if (next.newPage) break
            if (next.rows.isEmpty()) continue
            if (!next.keepWithNext) return lead + next.spaceBefore + next.header + next.rows.first()
            lead += next.spaceBefore + next.header + next.rows.sum()
        }
        return lead
    }
}
