package com.astroveda.app.ui.kundli.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.OutputStream

/**
 * Draws [PdfBlock]s onto A4 pages with [PdfDocument], laying text out with
 * [StaticLayout] in the system typeface. Call [render] off the main thread.
 */
internal class KundliPdfRenderer(
    private val charts: Map<PdfChart, Bitmap>,
    private val pageLabel: (page: Int, total: Int) -> String,
    footerBrand: String,
    footerAsk: String,
) {

    private val brandPaint = paint(13f, ACCENT, bold = true)
    private val titlePaint = paint(24f, INK, bold = true)
    private val subtitlePaint = paint(17f, INK)
    private val headingPaint = paint(15f, ACCENT, bold = true)
    private val subheadingPaint = paint(11.5f, INK, bold = true)
    private val bodyPaint = paint(10.5f, INK)
    private val mutedPaint = paint(9.5f, MUTED)
    private val labelPaint = paint(9.5f, MUTED)
    private val tableHeaderPaint = paint(9f, MUTED, bold = true)
    private val tablePaint = paint(9.5f, INK)
    private val footerPaint = paint(8f, MUTED)
    private val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = RULE; strokeWidth = 0.6f }
    private val headerFill = Paint().apply { color = HEADER_FILL }
    private val highlightFill = Paint().apply { color = HIGHLIGHT_FILL }
    private val accentFill = Paint().apply { color = ACCENT_BAR }
    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val footerBrandLayout = layout(footerBrand, footerPaint, (CONTENT_WIDTH / 2).toInt())
    private val footerAskLayout = layout(footerAsk, footerPaint)

    /** Writes the document to [out], reporting each finished page to [onPage]. */
    fun render(blocks: List<PdfBlock>, out: OutputStream, onPage: (done: Int, total: Int) -> Unit) {
        val items = measure(blocks)
        val pages = PdfPaginator.paginate(items.map { it.measure }, CONTENT_BOTTOM - CONTENT_TOP)
        val document = PdfDocument()
        try {
            pages.forEachIndexed { index, slices ->
                val page = document.startPage(PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, index + 1).create())
                drawFrame(page.canvas, index + 1, pages.size)
                slices.forEach { slice -> items[slice.block].draw(page.canvas, slice, CONTENT_TOP + slice.top) }
                document.finishPage(page)
                onPage(index + 1, pages.size)
            }
            document.writeTo(out)
        } finally {
            document.close()
        }
    }

    private fun measure(blocks: List<PdfBlock>): List<Item> {
        val items = mutableListOf<Item>()
        var newPage = false
        for (block in blocks) {
            if (block == PdfBlock.PageBreak) {
                newPage = true
                continue
            }
            items += item(block, newPage)
            newPage = false
        }
        return items
    }

    private fun item(block: PdfBlock, newPage: Boolean): Item = when (block) {
        is PdfBlock.Brand -> TextItem(layout(block.text, brandPaint), 0f, keepWithNext = true, newPage = newPage)
        is PdfBlock.Title -> TextItem(layout(block.text, titlePaint), 6f, keepWithNext = true, newPage = newPage)
        is PdfBlock.Subtitle -> TextItem(layout(block.text, subtitlePaint), 6f, keepWithNext = false, newPage = newPage)
        is PdfBlock.Heading -> HeadingItem(layout(block.text, headingPaint), newPage)
        is PdfBlock.SubHeading -> TextItem(layout(block.text, subheadingPaint), 12f, keepWithNext = true, newPage = newPage)
        is PdfBlock.Paragraph -> ParagraphItem(layout(block.text, if (block.muted) mutedPaint else bodyPaint), newPage)
        is PdfBlock.Fields -> FieldsItem(block, newPage)
        is PdfBlock.Table -> TableItem(block, newPage)
        is PdfBlock.Image -> ImageItem(charts.getValue(block.chart), newPage)
        PdfBlock.PageBreak -> error("PageBreak has no drawing")
    }

    private fun drawFrame(canvas: Canvas, page: Int, total: Int) {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), ACCENT_BAR_HEIGHT, accentFill)
        val ruleY = CONTENT_BOTTOM + FOOTER_GAP
        canvas.drawLine(MARGIN, ruleY, MARGIN + CONTENT_WIDTH, ruleY, rulePaint)
        drawLayout(canvas, footerBrandLayout, MARGIN, ruleY + 4f)
        val label = layout(pageLabel(page, total), footerPaint, (CONTENT_WIDTH / 2).toInt(), Layout.Alignment.ALIGN_OPPOSITE)
        drawLayout(canvas, label, MARGIN + CONTENT_WIDTH / 2, ruleY + 4f)
        drawLayout(canvas, footerAskLayout, MARGIN, ruleY + 4f + maxOf(footerBrandLayout.height, label.height))
    }

    private interface Item {
        val measure: Measure
        fun draw(canvas: Canvas, slice: Slice, top: Float)
    }

    private inner class TextItem(
        private val text: StaticLayout,
        spaceBefore: Float,
        keepWithNext: Boolean,
        newPage: Boolean,
    ) : Item {
        override val measure = Measure(
            rows = listOf(text.height.toFloat()),
            spaceBefore = spaceBefore,
            keepWithNext = keepWithNext,
            newPage = newPage,
        )

        override fun draw(canvas: Canvas, slice: Slice, top: Float) = drawLayout(canvas, text, MARGIN, top)
    }

    private inner class HeadingItem(private val text: StaticLayout, newPage: Boolean) : Item {
        override val measure = Measure(
            rows = listOf(text.height + HEADING_RULE_GAP),
            spaceBefore = 20f,
            keepWithNext = true,
            newPage = newPage,
        )

        override fun draw(canvas: Canvas, slice: Slice, top: Float) {
            drawLayout(canvas, text, MARGIN, top)
            val y = top + text.height + HEADING_RULE_GAP / 2
            canvas.drawLine(MARGIN, y, MARGIN + CONTENT_WIDTH, y, rulePaint)
        }
    }

    private inner class ParagraphItem(private val text: StaticLayout, newPage: Boolean) : Item {
        override val measure = Measure(
            rows = (0 until text.lineCount).map { (text.getLineBottom(it) - text.getLineTop(it)).toFloat() },
            spaceBefore = 6f,
            newPage = newPage,
        )

        override fun draw(canvas: Canvas, slice: Slice, top: Float) {
            val from = text.getLineTop(slice.from).toFloat()
            val to = text.getLineBottom(slice.until - 1).toFloat()
            canvas.save()
            canvas.translate(MARGIN, top - from)
            canvas.clipRect(0f, from, CONTENT_WIDTH, to)
            text.draw(canvas)
            canvas.restore()
        }
    }

    private inner class FieldsItem(block: PdfBlock.Fields, newPage: Boolean) : Item {
        private val labelWidth = CONTENT_WIDTH * 0.32f
        private val cells = block.rows.map { (label, value) ->
            layout(label, labelPaint, labelWidth.toInt()) to
                layout(value, bodyPaint, (CONTENT_WIDTH - labelWidth - CELL_PAD).toInt())
        }
        override val measure = Measure(
            rows = cells.map { (label, value) -> maxOf(label.height, value.height) + 2 * CELL_PAD },
            spaceBefore = 14f,
            newPage = newPage,
        )

        override fun draw(canvas: Canvas, slice: Slice, top: Float) {
            var y = top
            for (i in slice.from until slice.until) {
                val (label, value) = cells[i]
                drawLayout(canvas, label, MARGIN, y + CELL_PAD)
                drawLayout(canvas, value, MARGIN + labelWidth + CELL_PAD, y + CELL_PAD)
                y += measure.rows[i]
                canvas.drawLine(MARGIN, y, MARGIN + CONTENT_WIDTH, y, rulePaint)
            }
        }
    }

    private inner class TableItem(private val block: PdfBlock.Table, newPage: Boolean) : Item {
        private val columns = block.weights.sum().let { total -> block.weights.map { CONTENT_WIDTH * it / total } }
        private val headerCells = cellsOf(block.header, tableHeaderPaint)
        private val rowCells = block.rows.map { cellsOf(it, tablePaint) }
        override val measure = Measure(
            rows = rowCells.map { cells -> cells.maxOf { it.height } + 2 * CELL_PAD },
            header = headerCells.maxOf { it.height } + 2 * CELL_PAD,
            spaceBefore = 8f,
            newPage = newPage,
        )

        private fun cellsOf(texts: List<String>, paint: TextPaint) =
            texts.mapIndexed { i, text -> layout(text, paint, (columns[i] - 2 * CELL_PAD).toInt().coerceAtLeast(1)) }

        override fun draw(canvas: Canvas, slice: Slice, top: Float) {
            canvas.drawRect(MARGIN, top, MARGIN + CONTENT_WIDTH, top + measure.header, headerFill)
            drawCells(canvas, headerCells, top)
            var y = top + measure.header
            for (i in slice.from until slice.until) {
                val height = measure.rows[i]
                if (i in block.highlight) canvas.drawRect(MARGIN, y, MARGIN + CONTENT_WIDTH, y + height, highlightFill)
                drawCells(canvas, rowCells[i], y)
                y += height
                canvas.drawLine(MARGIN, y, MARGIN + CONTENT_WIDTH, y, rulePaint)
            }
        }

        private fun drawCells(canvas: Canvas, cells: List<StaticLayout>, y: Float) {
            var x = MARGIN
            cells.forEachIndexed { i, cell ->
                drawLayout(canvas, cell, x + CELL_PAD, y + CELL_PAD)
                x += columns[i]
            }
        }
    }

    private inner class ImageItem(private val bitmap: Bitmap, newPage: Boolean) : Item {
        override val measure = Measure(rows = listOf(CHART_SIZE), spaceBefore = 10f, newPage = newPage)

        override fun draw(canvas: Canvas, slice: Slice, top: Float) {
            val left = MARGIN + (CONTENT_WIDTH - CHART_SIZE) / 2
            canvas.drawBitmap(bitmap, null, RectF(left, top, left + CHART_SIZE, top + CHART_SIZE), bitmapPaint)
        }
    }

    private fun drawLayout(canvas: Canvas, layout: StaticLayout, x: Float, y: Float) {
        canvas.save()
        canvas.translate(x, y)
        layout.draw(canvas)
        canvas.restore()
    }

    private fun layout(
        text: String,
        paint: TextPaint,
        width: Int = CONTENT_WIDTH.toInt(),
        align: Layout.Alignment = Layout.Alignment.ALIGN_NORMAL,
    ): StaticLayout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
        .setAlignment(align)
        .setLineSpacing(0f, LINE_SPACING)
        .setIncludePad(true)
        .build()

    private fun paint(size: Float, color: Int, bold: Boolean = false) = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = size
        this.color = color
        typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
    }

    private companion object {
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        const val MARGIN = 48f
        const val CONTENT_WIDTH = PAGE_WIDTH - 2 * MARGIN
        const val CONTENT_TOP = 52f
        const val CONTENT_BOTTOM = PAGE_HEIGHT - 80f
        const val FOOTER_GAP = 16f
        const val ACCENT_BAR_HEIGHT = 6f
        const val HEADING_RULE_GAP = 6f
        const val CELL_PAD = 4f
        const val CHART_SIZE = 290f
        const val LINE_SPACING = 1.2f

        const val INK = 0xFF1F1B16.toInt()
        const val MUTED = 0xFF5F5A52.toInt()
        const val ACCENT = 0xFF8A5F00.toInt()
        const val ACCENT_BAR = 0xFFF5B800.toInt()
        const val RULE = 0xFFE3DCCD.toInt()
        const val HEADER_FILL = 0xFFF6F1E7.toInt()
        const val HIGHLIGHT_FILL = 0xFFFFF0C2.toInt()
    }
}
