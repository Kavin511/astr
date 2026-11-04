package com.astroveda.app.ui.kundli.pdf

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** Page packing for the Kundli PDF: breaks, repeated table headers, kept-together headings. */
class PdfPaginatorTest {

    private fun paginate(blocks: List<Measure>, pageHeight: Float = 100f) = PdfPaginator.paginate(blocks, pageHeight)

    @Test
    fun blocksThatFitShareOnePageWithTheirSpacing() {
        val pages = paginate(listOf(Measure(listOf(10f)), Measure(listOf(20f), spaceBefore = 5f)))
        assertEquals(listOf(listOf(Slice(0, 0, 1, 0f), Slice(1, 0, 1, 15f))), pages)
    }

    @Test
    fun aLongParagraphBreaksBetweenLines() {
        val pages = paginate(listOf(Measure(List(25) { 10f })), pageHeight = 95f)
        assertEquals(
            listOf(listOf(Slice(0, 0, 9, 0f)), listOf(Slice(0, 9, 18, 0f)), listOf(Slice(0, 18, 25, 0f))),
            pages,
        )
    }

    @Test
    fun tableHeaderIsRepeatedAboveEveryPart() {
        val pages = paginate(listOf(Measure(List(10) { 10f }, header = 10f)), pageHeight = 50f)
        assertEquals(listOf(0 until 4, 4 until 8, 8 until 10), pages.map { page -> page.single().let { it.from until it.until } })
    }

    @Test
    fun aTableWhoseHeaderAloneFitsStartsOnTheNextPage() {
        val pages = paginate(listOf(Measure(listOf(85f)), Measure(listOf(10f, 10f), header = 10f)))
        assertEquals(listOf(Slice(0, 0, 1, 0f)), pages[0])
        assertEquals(listOf(Slice(1, 0, 2, 0f)), pages[1])
    }

    @Test
    fun aHeadingNeverEndsAPage() {
        val pages = paginate(listOf(Measure(listOf(80f)), Measure(listOf(10f), keepWithNext = true), Measure(listOf(15f))))
        assertEquals(listOf(Slice(0, 0, 1, 0f)), pages[0])
        assertEquals(listOf(Slice(1, 0, 1, 0f), Slice(2, 0, 1, 10f)), pages[1])
    }

    @Test
    fun aHeadingAndSubheadingMoveTogetherWhenTheTableAfterThemDoesNotFit() {
        val pages = paginate(
            listOf(
                Measure(listOf(60f)),
                Measure(listOf(10f), keepWithNext = true),
                Measure(listOf(10f), keepWithNext = true),
                Measure(listOf(30f)),
            ),
        )
        assertEquals(listOf(Slice(0, 0, 1, 0f)), pages[0])
        assertEquals(listOf(Slice(1, 0, 1, 0f), Slice(2, 0, 1, 10f), Slice(3, 0, 1, 20f)), pages[1])
    }

    @Test
    fun aHeadingStaysWhenTheFirstLineAfterItFits() {
        val pages = paginate(listOf(Measure(listOf(70f)), Measure(listOf(10f), keepWithNext = true), Measure(listOf(10f, 10f, 10f))))
        assertEquals(listOf(Slice(0, 0, 1, 0f), Slice(1, 0, 1, 70f), Slice(2, 0, 2, 80f)), pages[0])
        assertEquals(listOf(Slice(2, 2, 3, 0f)), pages[1])
    }

    @Test
    fun newPageStartsAFreshPageButNeverALeadingBlankOne() {
        val pages = paginate(listOf(Measure(listOf(10f), newPage = true), Measure(listOf(10f), newPage = true)))
        assertEquals(listOf(listOf(Slice(0, 0, 1, 0f)), listOf(Slice(1, 0, 1, 0f))), pages)
    }

    @Test
    fun spaceBeforeIsDroppedAtTheTopOfAPage() {
        val pages = paginate(listOf(Measure(listOf(95f)), Measure(listOf(10f), spaceBefore = 20f)))
        assertEquals(listOf(Slice(1, 0, 1, 0f)), pages[1])
    }

    @Test
    fun aRowTallerThanAPageGetsAPageOfItsOwn() {
        val pages = paginate(listOf(Measure(listOf(10f)), Measure(listOf(150f)), Measure(listOf(10f))))
        assertEquals(listOf(listOf(Slice(0, 0, 1, 0f)), listOf(Slice(1, 0, 1, 0f)), listOf(Slice(2, 0, 1, 0f))), pages)
    }

    @Test
    fun emptyBlocksAreSkippedAndNoContentStillGivesOnePage() {
        assertEquals(listOf(emptyList<Slice>()), paginate(emptyList()))
        assertEquals(
            listOf(listOf(Slice(1, 0, 1, 0f))),
            paginate(listOf(Measure(emptyList(), newPage = true), Measure(listOf(10f)))),
        )
    }

    @Test
    fun aPageBreakOnAnEmptyBlockStillStartsTheNextBlockOnAFreshPage() {
        val pages = paginate(listOf(Measure(listOf(10f)), Measure(emptyList(), newPage = true), Measure(listOf(10f))))
        assertEquals(listOf(listOf(Slice(0, 0, 1, 0f)), listOf(Slice(2, 0, 1, 0f))), pages)
    }

    @Test
    fun everyRowLandsOnceInOrderAndInsideItsPage() {
        val random = Random(7)
        val pageHeight = 300f
        repeat(300) { round ->
            val blocks = List(random.nextInt(1, 12)) {
                Measure(
                    rows = List(random.nextInt(0, 30)) { random.nextInt(4, 40).toFloat() },
                    header = if (random.nextBoolean()) 12f else 0f,
                    spaceBefore = random.nextInt(0, 20).toFloat(),
                    keepWithNext = random.nextInt(4) == 0,
                    newPage = random.nextInt(6) == 0,
                )
            }
            val pages = PdfPaginator.paginate(blocks, pageHeight)
            val placed = pages.flatten()

            assertEquals("round $round: block order", placed.map { it.block }.sorted(), placed.map { it.block })
            blocks.forEachIndexed { i, block ->
                val rows = placed.filter { it.block == i }.flatMap { it.from until it.until }
                assertEquals("round $round block $i rows", block.rows.indices.toList(), rows)
                if (block.newPage && block.rows.isNotEmpty() && i != placed.first().block) {
                    assertTrue("round $round block $i starts a page", pages.any { it.first().block == i && it.first().from == 0 })
                }
            }
            pages.forEach { page ->
                assertTrue("round $round: no blank page", page.isNotEmpty())
                page.zipWithNext().forEach { (a, b) -> assertTrue("round $round: tops grow", b.top >= a.top) }
                page.forEach { slice ->
                    val block = blocks[slice.block]
                    val bottom = slice.top + block.header + (slice.from until slice.until).sumOf { block.rows[it].toDouble() }
                    assertTrue("round $round: $slice overflows ($bottom)", bottom <= pageHeight + 1e-3)
                }
            }
        }
    }
}
