package io.github.edocap2710.fiveeapp.core.sheet

import kotlin.math.floor

/** A [SheetList] laid out in some boxes, with the plain text each of them holds. */
data class ListLayout(
    val boxes: List<BoxLayout>,
    val texts: List<String>,
    val overflow: Boolean,
)

/**
 * Lays a [SheetList] out through several boxes at the largest size that fits. The boxes are read in columns: a box
 * much wider than the others holds several, and every box is split in two when that makes small text larger. An entry
 * of a few lines stays whole and a heading stays with what it heads, so neither is torn between two columns.
 */
internal class ListFitter(
    private val regular: FontMetrics,
    private val bold: FontMetrics,
) {
    private val bullet = if (regular.canEncode(BULLET)) "$BULLET" else "-"

    fun fit(
        list: SheetList,
        boxes: List<BoxSize>,
        maxFontSize: Float = TextFitter.DEFAULT_MULTI_LINE_MAX,
    ): ListLayout {
        require(boxes.isNotEmpty()) { "no boxes to lay out into" }
        val whole = largest(list, boxes, split = 1, maxFontSize)
        val best =
            if (whole.size >= COMFORTABLE_SIZE) {
                whole
            } else {
                maxOf(whole, largest(list, boxes, split = 2, maxFontSize), order)
            }
        if (list.compact != null && (best.layout.overflow || best.size < SMALLEST_LIST_SIZE)) {
            val text = TextFitter.multiLine(list.compact, boxes, regular, maxFontSize)
            val running = Attempt(text.boxes.first().fontSize, text.asList(list.compact))
            if (order.compare(running, best) > 0) return running.layout
        }
        // A single box keeps the whole text as its value, even when it cannot show it.
        val cut = best.layout.overflow && boxes.size == 1
        return if (cut) best.layout.copy(texts = listOf(list.text)) else best.layout
    }

    private class Attempt(
        val size: Float,
        val layout: ListLayout,
    )

    /** What shows everything comes first, then what is larger. */
    private val order = compareBy<Attempt>({ !it.layout.overflow }, { it.size })

    private fun TextLayout.asList(text: String): ListLayout {
        val texts = boxes.singleOrNull()?.let { listOf(text) }
        return ListLayout(boxes, texts ?: boxes.map { box -> box.runs.joinToString("\n") { it.text } }, overflow)
    }

    private fun largest(
        list: SheetList,
        boxes: List<BoxSize>,
        split: Int,
        maxFontSize: Float,
    ): Attempt {
        val columns = columns(boxes, split)
        var size = maxFontSize
        while (true) {
            val layout = place(wrap(list, columns.minOf { it.width } / size), boxes.size, columns, size)
            if (!layout.overflow || size <= TextFitter.MIN_FONT_SIZE) return Attempt(size, layout)
            size = (size - TextFitter.SIZE_STEP).coerceAtLeast(TextFitter.MIN_FONT_SIZE)
        }
    }

    /** A column of the box number [box], from [x]; [height] is without the padding. */
    private class Column(
        val box: Int,
        val x: Float,
        val top: Float,
        val width: Float,
        val height: Float,
    )

    private fun columns(
        boxes: List<BoxSize>,
        split: Int,
    ): List<Column> {
        val narrowest = boxes.minOf { it.width }
        return boxes.flatMapIndexed { index, box ->
            val count = floor(box.width / narrowest).toInt() * split
            val width = (box.width - 2 * TextFitter.PADDING - (count - 1) * COLUMN_GAP) / count
            List(count) { column ->
                Column(
                    index,
                    TextFitter.PADDING + column * (width + COLUMN_GAP),
                    box.height - TextFitter.PADDING,
                    width,
                    box.height - 2 * TextFitter.PADDING,
                )
            }
        }
    }

    /** Text in one font at [x], in units of the font size. */
    private data class Piece(
        val text: String,
        val x: Float,
        val bold: Boolean,
    )

    /**
     * One line at font size 1. It needs [gap] lines of room above it, except at the top of a column, and is only
     * placed where [together] lines fit, itself included.
     */
    private class Line(
        val pieces: List<Piece>,
        val gap: Float,
        val together: Float,
        val continues: Boolean,
    )

    private fun wrap(
        list: SheetList,
        width: Float,
    ): List<Line> {
        val lines = ArrayDeque<Line>()
        // From the last entry up: a heading has to know how much of the next entry to keep with it.
        var next = 0f
        list.lines.asReversed().forEach { entry ->
            val rows = rows(entry, width)
            val heading = entry is SheetLine.Heading
            val whole = heading || rows.size <= LONGEST_WHOLE_ENTRY
            val kept = (if (whole) rows.size.toFloat() else SHORTEST_PART) + if (heading) next else 0f
            rows.indices.reversed().forEach { index ->
                lines.addFirst(
                    Line(
                        rows[index],
                        gap = if (heading && index == 0) HEADING_GAP else 0f,
                        together = (kept - index).coerceAtLeast(1f),
                        continues = index > 0,
                    ),
                )
            }
            next = kept
        }
        return lines
    }

    private fun rows(
        entry: SheetLine,
        width: Float,
    ): List<List<Piece>> =
        when (entry) {
            is SheetLine.Heading -> {
                rows(words(entry.text, bold = true), width, indent = 0f)
            }

            is SheetLine.Paragraph -> {
                entry.text.split('\n').flatMap { rows(words(it, bold = false), width, indent = 0f) }
            }

            is SheetLine.Item -> {
                val indent = regular.width("$bullet ")
                val label = entry.label?.let { words("$it:", bold = true) }.orEmpty()
                val rows =
                    entry.content.split('\n').flatMapIndexed { index, line ->
                        val words = words(line, bold = false)
                        rows(if (index == 0) label + words else words, width, indent)
                    }
                listOf(listOf(Piece(bullet, 0f, bold = false)) + rows.first()) + rows.drop(1)
            }
        }

    private data class Word(
        val text: String,
        val bold: Boolean,
    )

    private fun words(
        text: String,
        bold: Boolean,
    ) = text.split(' ').filter { it.isNotEmpty() }.map { Word(it, bold) }

    private fun font(bold: Boolean) = if (bold) this.bold else regular

    /** Greedy word wrap to [width], starting every row at [indent]. Always at least one row. */
    private fun rows(
        words: List<Word>,
        width: Float,
        indent: Float,
    ): List<List<Piece>> {
        val rows = mutableListOf<List<Piece>>()
        var row = listOf<Piece>()
        var end = indent
        words.flatMap { it.broken(width - indent) }.forEach { word ->
            val font = font(word.bold)
            val space = if (row.isEmpty()) 0f else font.width(" ")
            val length = font.width(word.text)
            if (row.isNotEmpty() && end + space + length > width) {
                rows += row
                row = listOf(Piece(word.text, indent, word.bold))
                end = indent + length
            } else {
                val last = row.lastOrNull()
                row =
                    if (last != null && last.bold == word.bold) {
                        row.dropLast(1) + last.copy(text = "${last.text} ${word.text}")
                    } else {
                        row + Piece(word.text, end + space, word.bold)
                    }
                end += space + length
            }
        }
        rows += row
        return rows
    }

    /** A word longer than [width] in parts that fill a row each. */
    private fun Word.broken(width: Float): List<Word> {
        val font = font(bold)
        val parts = mutableListOf<Word>()
        var rest = text
        while (font.width(rest) > width && rest.length > 1) {
            val cut = (1..rest.length).last { it == 1 || font.width(rest.take(it)) <= width }
            parts += Word(rest.take(cut), bold)
            rest = rest.drop(cut)
        }
        return parts + Word(rest, bold)
    }

    private fun place(
        lines: List<Line>,
        boxCount: Int,
        columns: List<Column>,
        size: Float,
    ): ListLayout {
        val pitch = size * TextFitter.LINE_SPACING
        val glyphs = (regular.ascent + regular.descent) * size
        val runs = List(boxCount) { mutableListOf<TextRun>() }
        val texts = List(boxCount) { StringBuilder() }
        var number = 0
        // Lines used in the current column, gaps included.
        var used = 0f

        fun fits(end: Float) = glyphs + (end - 1) * pitch <= columns[number].height + FIT_TOLERANCE
        lines.forEach { line ->
            if (used > 0f && !fits(used + line.gap + line.together)) {
                number++
                used = 0f
            }
            if (number == columns.size || !fits(used + 1)) {
                return ListLayout(runs.map { BoxLayout(size, it) }, texts.map { "$it" }, overflow = true)
            }
            if (used > 0f) used += line.gap
            val column = columns[number]
            val baseline = column.top - regular.ascent * size - used * pitch
            line.pieces.forEach { runs[column.box] += TextRun(it.text, column.x + it.x * size, baseline, it.bold) }
            val text = texts[column.box]
            if (text.isNotEmpty()) text.append(if (line.continues) ' ' else '\n')
            text.append(line.pieces.joinToString(" ") { it.text })
            used += 1
        }
        return ListLayout(runs.map { BoxLayout(size, it) }, texts.map { "$it" }, overflow = false)
    }

    private companion object {
        const val BULLET = '•'

        /** Between two columns of one box, in points. */
        const val COLUMN_GAP = 6f

        /** Room above a heading, in lines. */
        const val HEADING_GAP = 0.4f

        /** From this size on, one column is not split to make the text larger. */
        const val COMFORTABLE_SIZE = 7f

        /** Below this size, running text that comes out larger reads better than a list. */
        const val SMALLEST_LIST_SIZE = 5.5f

        /** Entries up to this many lines are never split between columns; of longer ones two lines stay together. */
        const val LONGEST_WHOLE_ENTRY = 4
        const val SHORTEST_PART = 2f
        const val FIT_TOLERANCE = 0.01f
    }
}
