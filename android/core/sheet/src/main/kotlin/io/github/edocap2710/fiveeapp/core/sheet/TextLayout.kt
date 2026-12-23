package io.github.edocap2710.fiveeapp.core.sheet

import java.text.Normalizer
import kotlin.math.floor

/** Metrics of the font text is drawn with, as the PDF library reports them. */
interface FontMetrics {
    /** Advance width of [text] at font size 1 (multiply by the size to get points). */
    fun width(text: String): Float

    /** Whether the font's encoding has a glyph code for [char]. */
    fun canEncode(char: Char): Boolean

    /** Height above the baseline of capital letters at font size 1. */
    val capHeight: Float get() = HELVETICA_CAP_HEIGHT

    /** Height above the baseline of the tallest glyphs at font size 1. */
    val ascent: Float get() = HELVETICA_ASCENT

    /** Depth below the baseline at font size 1 (positive). */
    val descent: Float get() = HELVETICA_DESCENT

    companion object {
        /** Helvetica (the font both sheets use) metrics from its AFM. */
        const val HELVETICA_CAP_HEIGHT = 0.718f
        const val HELVETICA_ASCENT = 0.718f
        const val HELVETICA_DESCENT = 0.207f
    }
}

/** Text on one line at [x], [baseline], relative to the lower left corner of its box. */
data class TextRun(
    val text: String,
    val x: Float,
    val baseline: Float,
    val bold: Boolean = false,
)

/** Text laid out in one box. */
data class BoxLayout(
    val fontSize: Float,
    val runs: List<TextRun>,
)

/** Result of laying out a text: one [BoxLayout] per box, and whether some text did not fit and was cut. */
data class TextLayout(
    val boxes: List<BoxLayout>,
    val overflow: Boolean,
)

/** Width and height of a box, in points. */
data class BoxSize(
    val width: Float,
    val height: Float,
)

/**
 * Fits text into form boxes: single-line text shrinks to the box width; multi-line text is word-wrapped and shrunk
 * until it fits, flowing through several boxes at one size when given more than one. Text that does not fit even at
 * [MIN_FONT_SIZE] is cut (single line: with an ellipsis) and reported as overflow.
 */
object TextFitter {
    const val MIN_FONT_SIZE = 4f
    const val DEFAULT_SINGLE_LINE_MAX = 10f

    /** One line smaller than this becomes two, when they can be larger. */
    private const val READABLE_SIZE = 6f
    const val DEFAULT_MULTI_LINE_MAX = 9f
    const val PADDING = 2f
    const val LINE_SPACING = 1.15f
    internal const val SIZE_STEP = 0.25f
    private const val FIT_TOLERANCE = 0.01f
    private const val ELLIPSIS = "…"

    /** Lays out [text] on one line of [box]. */
    fun singleLine(
        text: String,
        box: BoxSize,
        align: TextAlign,
        font: FontMetrics,
        maxFontSize: Float = DEFAULT_SINGLE_LINE_MAX,
    ): TextLayout {
        if (text.isEmpty()) return TextLayout(listOf(BoxLayout(maxFontSize, emptyList())), overflow = false)
        val innerWidth = (box.width - 2 * PADDING).coerceAtLeast(1f)
        val byHeight = (box.height - PADDING) / LINE_SPACING
        val byWidth = innerWidth / font.width(text).coerceAtLeast(Float.MIN_VALUE)
        val size = minOf(maxFontSize, byHeight, byWidth).coerceAtLeast(MIN_FONT_SIZE)
        var line = text
        var overflow = false
        if (font.width(line) * size > innerWidth + FIT_TOLERANCE) {
            overflow = true
            line = truncate(text, innerWidth, size, font)
        }
        val lineWidth = font.width(line) * size
        val x =
            when (align) {
                TextAlign.Left -> PADDING
                TextAlign.Center -> (box.width - lineWidth) / 2
                TextAlign.Right -> box.width - PADDING - lineWidth
            }
        // Centre the capitals vertically; descenders may use the padding.
        val baseline = (box.height - font.capHeight * size) / 2
        return TextLayout(listOf(BoxLayout(size, listOf(TextRun(line, x, baseline)))), overflow)
    }

    /** One line, or two when that makes a long text, such as the name of a magic weapon, much easier to read. */
    fun oneOrTwoLines(
        text: String,
        box: BoxSize,
        align: TextAlign,
        font: FontMetrics,
        maxFontSize: Float = DEFAULT_SINGLE_LINE_MAX,
    ): TextLayout {
        val one = singleLine(text, box, align, font, maxFontSize)
        val size = one.boxes.single().fontSize
        if (!one.overflow && size >= READABLE_SIZE) return one
        val halves =
            text.indices
                .filter { text[it] == ' ' }
                .map { listOf(text.take(it), text.drop(it + 1)) }
                .minByOrNull { lines -> lines.maxOf(font::width) } ?: return one
        val two = stacked(halves, box, align, font, maxFontSize)
        return if (two.boxes.single().fontSize > size) two else one
    }

    /** Lays out [lines] one above the other in [box], at the largest size at which all of them fit. */
    fun stacked(
        lines: List<String>,
        box: BoxSize,
        align: TextAlign,
        font: FontMetrics,
        maxFontSize: Float = DEFAULT_SINGLE_LINE_MAX,
    ): TextLayout {
        val pitch = (box.height - PADDING) / lines.size
        val row = BoxSize(box.width, pitch + PADDING)
        val size = lines.minOf { singleLine(it, row, align, font, maxFontSize).boxes.single().fontSize }
        val rows = lines.map { singleLine(it, row, align, font, size) }
        val runs =
            rows.flatMapIndexed { index, layout ->
                val below = pitch * (lines.size - 1 - index)
                layout.boxes
                    .single()
                    .runs
                    .map { it.copy(baseline = it.baseline + below) }
            }
        return TextLayout(listOf(BoxLayout(size, runs)), overflow = rows.any { it.overflow })
    }

    /** Lays out [text] word-wrapped through [boxes] in order, left-aligned, at the largest size that fits. */
    fun multiLine(
        text: String,
        boxes: List<BoxSize>,
        font: FontMetrics,
        maxFontSize: Float = DEFAULT_MULTI_LINE_MAX,
    ): TextLayout {
        require(boxes.isNotEmpty()) { "no boxes to lay out into" }
        var size = maxFontSize
        while (true) {
            val lines = wrap(text, boxes.minOf { it.width } - 2 * PADDING, size, font)
            val capacities = boxes.map { linesThatFit(it, size, font) }
            val fits = lines.size <= capacities.sum()
            if (fits || size <= MIN_FONT_SIZE) {
                return place(lines, boxes, capacities, size, font, overflow = !fits)
            }
            size = (size - SIZE_STEP).coerceAtLeast(MIN_FONT_SIZE)
        }
    }

    private fun linesThatFit(
        box: BoxSize,
        size: Float,
        font: FontMetrics,
    ): Int {
        val usable = box.height - 2 * PADDING - (font.ascent + font.descent) * size
        return if (usable < 0) 0 else 1 + floor(usable / (size * LINE_SPACING)).toInt()
    }

    private fun place(
        lines: List<String>,
        boxes: List<BoxSize>,
        capacities: List<Int>,
        size: Float,
        font: FontMetrics,
        overflow: Boolean,
    ): TextLayout {
        var next = 0
        val layouts =
            boxes.mapIndexed { index, box ->
                val count = minOf(capacities[index], lines.size - next).coerceAtLeast(0)
                val top = box.height - PADDING - font.ascent * size
                val runs =
                    (0 until count)
                        .map { i ->
                            TextRun(lines[next + i], PADDING, top - i * size * LINE_SPACING)
                        }.filter { it.text.isNotEmpty() }
                next += count
                BoxLayout(size, runs)
            }
        return TextLayout(layouts, overflow)
    }

    /** Greedy word wrap of [text] (paragraphs split on newlines) to [width] points at [size]. */
    fun wrap(
        text: String,
        width: Float,
        size: Float,
        font: FontMetrics,
    ): List<String> {
        val limit = width / size
        return text.split('\n').flatMap { paragraph -> wrapParagraph(paragraph, limit, font) }
    }

    private fun wrapParagraph(
        paragraph: String,
        limit: Float,
        font: FontMetrics,
    ): List<String> {
        val lines = mutableListOf<String>()
        var current = ""
        paragraph.split(' ').filter { it.isNotEmpty() }.forEach { word ->
            val candidate = if (current.isEmpty()) word else "$current $word"
            when {
                font.width(candidate) <= limit -> {
                    current = candidate
                }

                font.width(word) <= limit -> {
                    lines += current
                    current = word
                }

                else -> {
                    // A word longer than the line: break it where it reaches the edge.
                    if (current.isNotEmpty()) lines += current
                    var rest = word
                    while (font.width(rest) > limit && rest.length > 1) {
                        val cut = (1..rest.length).last { font.width(rest.take(it)) <= limit || it == 1 }
                        lines += rest.take(cut)
                        rest = rest.drop(cut)
                    }
                    current = rest
                }
            }
        }
        lines += current
        return lines
    }

    private fun truncate(
        text: String,
        width: Float,
        size: Float,
        font: FontMetrics,
    ): String {
        val ellipsis = if (font.canEncode(ELLIPSIS[0])) ELLIPSIS else "..."
        var end = text.length
        while (end > 0 && font.width(text.take(end).trimEnd() + ellipsis) * size > width) end--
        return if (end == 0) "" else text.take(end).trimEnd() + ellipsis
    }
}

/** Makes user text drawable with a font: normalises line breaks and replaces characters the font cannot encode. */
object TextSanitizer {
    private val combiningMarks = Regex("\\p{Mn}+")

    /** Returns [text] with tabs as spaces, CR/CRLF as LF (spaces unless [multiLine]), unencodable chars replaced. */
    fun clean(
        text: String,
        multiLine: Boolean,
        font: FontMetrics,
    ): String {
        val normalized =
            Normalizer
                .normalize(text, Normalizer.Form.NFC)
                .replace("\r\n", "\n")
                .replace('\r', '\n')
                .replace('\t', ' ')
                .let { if (multiLine) it else it.replace('\n', ' ') }
        return buildString {
            normalized.forEach { char ->
                when {
                    char == '\n' || font.canEncode(char) -> append(char)
                    else -> append(fallback(char, font))
                }
            }
        }.trimEnd()
    }

    private fun fallback(
        char: Char,
        font: FontMetrics,
    ): String {
        val base = combiningMarks.replace(Normalizer.normalize(char.toString(), Normalizer.Form.NFD), "")
        if (base.isNotEmpty() && base.all(font::canEncode)) return base
        val replacement =
            when (char) {
                '\u0141' -> "L"
                '\u0142' -> "l"
                '\u0110' -> "D"
                '\u0111' -> "d"
                '\u0131' -> "i"
                '\u2010', '\u2011', '\u2012', '\u2212' -> "-"
                '\u00A0', '\u2009', '\u202F' -> " "
                else -> "?"
            }
        return if (replacement.all(font::canEncode)) replacement else "?"
    }
}
