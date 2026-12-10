package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.body.Align
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.plainText

private val CellPaddingHorizontal = 10.dp
private val CellPaddingVertical = 8.dp
private val TableShape = RoundedCornerShape(8.dp)

/** One placed cell of a table grid; [content] and [blocks] are empty for padding cells. */
@Immutable
internal data class GridCell(
    val row: Int,
    val column: Int,
    val span: Int,
    val align: Align,
    val header: Boolean,
    val content: List<Inline>,
    val blocks: List<Block>,
)

/** A table flattened into positioned cells. */
@Immutable
internal data class TableGrid(
    val columnCount: Int,
    val rowCount: Int,
    val cells: List<GridCell>,
    /** Relative width preference of each column, from the contract's `w` (1..12); null when absent. */
    val weights: List<Int?>,
)

/**
 * Lays out [table] on a grid: the column labels form a header row, rows shorter than the columns are
 * padded, and a cell spanning several columns takes their positions (contract §4.3).
 */
internal fun Block.Table.toGrid(): TableGrid {
    val hasHeader = cols.any { it.label.plainText().isNotBlank() }
    val cells = mutableListOf<GridCell>()
    var rowIndex = 0
    val rowWidths = mutableListOf<Int>()

    fun alignOf(column: Int) = cols.getOrNull(column)?.align ?: Align.Left

    if (hasHeader) {
        cols.forEachIndexed { column, col ->
            cells += GridCell(rowIndex, column, 1, alignOf(column), true, col.label, emptyList())
        }
        rowWidths += cols.size
        rowIndex++
    }
    rows.forEach { row ->
        var column = 0
        row.forEach { cell ->
            val span = cell.span.coerceAtLeast(1)
            cells +=
                GridCell(rowIndex, column, span, alignOf(column), false, cell.content.orEmpty(), cell.blocks.orEmpty())
            column += span
        }
        rowWidths += column
        rowIndex++
    }
    val columnCount = maxOf(cols.size, rowWidths.maxOrNull() ?: 0)
    // Pad short rows with empty cells so that every row has the same background and height.
    for (row in 0 until rowIndex) {
        val width = rowWidths[row]
        if (width < columnCount) {
            val header = hasHeader && row == 0
            cells += GridCell(row, width, columnCount - width, alignOf(width), header, emptyList(), emptyList())
        }
    }
    return TableGrid(
        columnCount = columnCount,
        rowCount = rowIndex,
        cells = cells.sortedWith(compareBy({ it.row }, { it.column })),
        weights = List(columnCount) { cols.getOrNull(it)?.weight },
    )
}

/**
 * Widths of the columns of a table, in pixels, given each column's narrowest ([min], longest word) and
 * widest ([max], no wrapping) width and the [available] width.
 *
 * - If the natural widths fit, the leftover space is shared in proportion to [weights].
 * - If only the narrowest widths fit, columns shrink from their natural width towards the narrowest.
 * - Otherwise the narrowest widths are used and the table is wider than [available] (it scrolls).
 */
internal fun solveColumnWidths(
    min: IntArray,
    max: IntArray,
    weights: DoubleArray,
    available: Int,
): IntArray {
    val sumMax = max.sum()
    val sumMin = min.sum()
    return when {
        max.isEmpty() -> {
            IntArray(0)
        }

        sumMax <= available -> {
            val total = weights.sum()
            val extra = available - sumMax
            val widths = IntArray(max.size) { max[it] + if (total > 0) (extra * weights[it] / total).toInt() else 0 }
            // Hand the rounding remainder to the last column so the table fills the width exactly.
            widths[widths.lastIndex] += available - widths.sum()
            widths
        }

        sumMin >= available -> {
            min.copyOf()
        }

        else -> {
            val room = (available - sumMin).toDouble() / (sumMax - sumMin)
            val widths = IntArray(max.size) { min[it] + ((max[it] - min[it]) * room).toInt() }
            widths[widths.lastIndex] += available - widths.sum()
            widths
        }
    }
}

/**
 * Column weights for [solveColumnWidths]: the contract's `w`, with the average of the given ones for
 * columns without one; without any `w` the natural widths decide.
 */
internal fun columnWeights(
    declared: List<Int?>,
    natural: IntArray,
): DoubleArray {
    val given = declared.filterNotNull()
    if (given.isEmpty()) return DoubleArray(natural.size) { natural[it].toDouble().coerceAtLeast(1.0) }
    val fallback = given.average()
    return DoubleArray(natural.size) { declared.getOrNull(it)?.toDouble() ?: fallback }
}

@Composable
internal fun TableBlock(
    table: Block.Table,
    ctx: RenderContext,
) {
    val grid = remember(table) { table.toGrid() }
    if (grid.columnCount == 0) return
    val typography = MaterialTheme.typography
    val cellCtx = ctx.copy(textStyle = typography.bodyMedium)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (table.caption.plainText().isNotBlank()) {
            InlineText(
                table.caption,
                ctx,
                Modifier.semantics { heading() },
                style = typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
        }
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val available = constraints.maxWidth
            Column(
                Modifier
                    .horizontalScroll(rememberScrollState())
                    .clip(TableShape)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, TableShape),
            ) {
                TableGridLayout(grid, cellCtx, available)
            }
        }
        table.foot.forEach { note ->
            InlineText(note, ctx, Modifier.padding(horizontal = 4.dp), style = typography.bodySmall)
        }
    }
}

@Composable
private fun TableGridLayout(
    grid: TableGrid,
    ctx: RenderContext,
    available: Int,
) {
    val colors = MaterialTheme.colorScheme
    Layout(
        content = {
            grid.cells.forEach { cell ->
                val background =
                    when {
                        cell.header -> colors.secondaryContainer
                        cell.row % 2 == 0 -> colors.surfaceContainerLow
                        else -> colors.surface
                    }
                GridCellContent(cell, ctx, Modifier.background(background))
            }
        },
    ) { measurables, _ ->
        val min = IntArray(grid.columnCount)
        val max = IntArray(grid.columnCount)
        grid.cells.forEachIndexed { index, cell ->
            if (cell.span == 1) {
                val measurable = measurables[index]
                min[cell.column] = maxOf(min[cell.column], measurable.minIntrinsicWidth(Constraints.Infinity))
                max[cell.column] = maxOf(max[cell.column], measurable.maxIntrinsicWidth(Constraints.Infinity))
            }
        }
        for (column in 0 until grid.columnCount) max[column] = maxOf(max[column], min[column])
        val widths = solveColumnWidths(min, max, columnWeights(grid.weights, max), available)
        val starts = IntArray(grid.columnCount + 1)
        for (column in 0 until grid.columnCount) starts[column + 1] = starts[column] + widths[column]

        fun widthOf(cell: GridCell) = starts[cell.column + cell.span] - starts[cell.column]
        val rowHeights = IntArray(grid.rowCount)
        grid.cells.forEachIndexed { index, cell ->
            rowHeights[cell.row] = maxOf(rowHeights[cell.row], measurables[index].minIntrinsicHeight(widthOf(cell)))
        }
        val rowTops = IntArray(grid.rowCount + 1)
        for (row in 0 until grid.rowCount) rowTops[row + 1] = rowTops[row] + rowHeights[row]

        val placeables =
            grid.cells.mapIndexed { index, cell ->
                val width = widthOf(cell)
                measurables[index].measure(Constraints.fixed(width, rowHeights[cell.row]))
            }
        layout(starts.last(), rowTops.last()) {
            placeables.forEachIndexed { index, placeable ->
                val cell = grid.cells[index]
                placeable.placeRelative(starts[cell.column], rowTops[cell.row])
            }
        }
    }
}

@Composable
private fun GridCellContent(
    cell: GridCell,
    ctx: RenderContext,
    modifier: Modifier,
) {
    val textAlign =
        when (cell.align) {
            Align.Left -> TextAlign.Start
            Align.Center -> TextAlign.Center
            Align.Right -> TextAlign.End
        }
    val style = if (cell.header) ctx.textStyle.copy(fontWeight = FontWeight.Bold) else ctx.textStyle
    val padded = modifier.padding(horizontal = CellPaddingHorizontal, vertical = CellPaddingVertical)
    if (cell.blocks.isNotEmpty()) {
        RenderBlocks(cell.blocks, ctx, padded, spacing = 4.dp)
    } else {
        InlineText(cell.content, ctx, padded, style = style, textAlign = textAlign)
    }
}
