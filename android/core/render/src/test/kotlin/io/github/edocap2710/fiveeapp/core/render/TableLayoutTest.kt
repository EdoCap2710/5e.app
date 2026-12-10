package io.github.edocap2710.fiveeapp.core.render

import io.github.edocap2710.fiveeapp.core.model.body.Align
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.TableCell
import io.github.edocap2710.fiveeapp.core.model.body.TableColumn
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TableLayoutTest {
    private fun text(value: String) = listOf<Inline>(Inline.Text(value))

    private fun cell(
        value: String,
        span: Int = 1,
    ) = TableCell(content = text(value), span = span)

    private val sample =
        Block.Table(
            cols =
                listOf(
                    TableColumn(text("d8"), Align.Center, weight = 2),
                    TableColumn(text("Effect")),
                    TableColumn(text("Damage"), Align.Right),
                ),
            rows =
                listOf(
                    listOf(cell("1"), cell("Glow"), cell("1d6")),
                    listOf(cell("2–3", span = 2)),
                    listOf(cell("4"), cell("Short")),
                ),
        )

    @Test
    fun columnLabelsFormAHeaderRow() {
        val grid = sample.toGrid()
        assertEquals(3, grid.columnCount)
        assertEquals(4, grid.rowCount)
        val header = grid.cells.filter { it.row == 0 }
        assertEquals(listOf("d8", "Effect", "Damage"), header.map { (it.content.single() as Inline.Text).value })
        assertTrue(header.all { it.header })
        assertEquals(listOf(Align.Center, Align.Left, Align.Right), header.map { it.align })
    }

    @Test
    fun tableWithoutLabelsHasNoHeaderRow() {
        val grid =
            Block
                .Table(
                    cols = listOf(TableColumn(), TableColumn()),
                    rows = listOf(listOf(cell("a"), cell("b"))),
                ).toGrid()
        assertEquals(1, grid.rowCount)
        assertFalse(grid.cells.any { it.header })
    }

    @Test
    fun shortRowsArePaddedToTheFullWidth() {
        val grid = sample.toGrid()
        for (row in 0 until grid.rowCount) {
            assertEquals("row $row", 3, grid.cells.filter { it.row == row }.sumOf { it.span })
        }
        val spanning = grid.cells.single { it.row == 2 && it.span == 2 && it.content.isNotEmpty() }
        assertEquals(0, spanning.column)
        val padding = grid.cells.single { it.row == 2 && it.content.isEmpty() }
        assertEquals(2, padding.column)
    }

    @Test
    fun rowsWiderThanTheColumnsExtendTheGrid() {
        val grid = Block.Table(cols = listOf(TableColumn()), rows = listOf(listOf(cell("a"), cell("b")))).toGrid()
        assertEquals(2, grid.columnCount)
    }

    @Test
    fun declaredWeightsAreKept() {
        assertEquals(listOf(2, null, null), sample.toGrid().weights)
    }

    @Test
    fun naturalWidthsFillTheSpaceInProportionToWeights() {
        val widths = solveColumnWidths(intArrayOf(10, 10), intArrayOf(100, 100), doubleArrayOf(1.0, 3.0), 400)
        assertArrayEquals(intArrayOf(150, 250), widths)
    }

    @Test
    fun columnsShrinkTowardsTheirLongestWordWhenSpaceIsShort() {
        val widths = solveColumnWidths(intArrayOf(20, 20), intArrayOf(100, 200), doubleArrayOf(1.0, 1.0), 200)
        assertEquals(200, widths.sum())
        assertTrue(widths[0] in 20..100 && widths[1] in 20..200)
        assertTrue(widths[1] > widths[0])
    }

    @Test
    fun tableScrollsWhenEvenTheLongestWordsDoNotFit() {
        val widths = solveColumnWidths(intArrayOf(80, 90), intArrayOf(100, 200), doubleArrayOf(1.0, 1.0), 120)
        assertArrayEquals(intArrayOf(80, 90), widths)
    }

    @Test
    fun weightsFallBackToTheAverageOfTheDeclaredOnes() {
        val weights = columnWeights(listOf(2, null, 4), intArrayOf(10, 10, 10))
        assertArrayEquals(doubleArrayOf(2.0, 3.0, 4.0), weights, 0.0)
    }

    @Test
    fun withoutDeclaredWeightsTheNaturalWidthsDecide() {
        val weights = columnWeights(listOf(null, null), intArrayOf(10, 30))
        assertArrayEquals(doubleArrayOf(10.0, 30.0), weights, 0.0)
    }
}
