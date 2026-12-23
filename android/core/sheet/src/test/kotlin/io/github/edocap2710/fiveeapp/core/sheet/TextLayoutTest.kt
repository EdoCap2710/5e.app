package io.github.edocap2710.fiveeapp.core.sheet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextLayoutTest {
    private val font = FakeFont

    @Test
    fun singleLineUsesTheCapWhenTextIsShort() {
        val layout = TextFitter.singleLine("12", BoxSize(60f, 30f), TextAlign.Left, font, maxFontSize = 14f)
        assertEquals(14f, layout.boxes.single().fontSize)
        assertFalse(layout.overflow)
    }

    @Test
    fun singleLineShrinksToTheBoxWidth() {
        val text = "Bracers of archery and a very long name"
        val layout = TextFitter.singleLine(text, BoxSize(100f, 14f), TextAlign.Left, font)
        val part = layout.boxes.single()
        assertTrue(font.width(text) * part.fontSize <= 100f - 2 * TextFitter.PADDING + 0.01f)
        assertEquals(text, part.runs.single().text)
        assertFalse(layout.overflow)
    }

    @Test
    fun singleLineThatExactlyFitsTheWidthIsNotCut() {
        // 0.1 does not add up exactly in floating point; the fitted size must not be reported as overflow.
        val metrics =
            object : FontMetrics by FakeFont {
                override fun width(text: String) = text.length * 0.1f
            }
        repeat(50) { length ->
            val text = "x".repeat(length + 30)
            val layout = TextFitter.singleLine(text, BoxSize(37.3f, 40f), TextAlign.Left, metrics)
            assertFalse(text, layout.overflow)
        }
    }

    @Test
    fun singleLineCutsWithAnEllipsisBelowTheMinimumSize() {
        val text = "x".repeat(200)
        val layout = TextFitter.singleLine(text, BoxSize(40f, 10f), TextAlign.Left, font)
        val run =
            layout.boxes
                .single()
                .runs
                .single()
        assertEquals(TextFitter.MIN_FONT_SIZE, layout.boxes.single().fontSize)
        assertTrue(run.text.endsWith("…"))
        assertTrue(font.width(run.text) * TextFitter.MIN_FONT_SIZE <= 40f - 2 * TextFitter.PADDING)
        assertTrue(layout.overflow)
    }

    @Test
    fun singleLineAlignsInsideTheBox() {
        val box = BoxSize(100f, 20f)
        val left =
            TextFitter
                .singleLine("ab", box, TextAlign.Left, font)
                .boxes
                .single()
                .runs
                .single()
        val center = TextFitter.singleLine("ab", box, TextAlign.Center, font).boxes.single()
        val right = TextFitter.singleLine("ab", box, TextAlign.Right, font).boxes.single()
        val width = font.width("ab") * center.fontSize
        assertEquals(TextFitter.PADDING, left.x, 0.01f)
        assertEquals((100f - width) / 2, center.runs.single().x, 0.01f)
        assertEquals(100f - TextFitter.PADDING - width, right.runs.single().x, 0.01f)
    }

    @Test
    fun wrapKeepsParagraphsAndBreaksLongWords() {
        val lines = TextFitter.wrap("aaaa bbbb cccc\n\ndddddddddddd", width = 20f, size = 4f, font = font)
        // 20 pt at size 4 holds 10 characters of advance 0.5.
        assertEquals(listOf("aaaa bbbb", "cccc", "", "dddddddddd", "dd"), lines)
    }

    @Test
    fun multiLineShrinksUntilTheTextFits() {
        val text = List(40) { "word$it" }.joinToString(" ")
        val layout = TextFitter.multiLine(text, listOf(BoxSize(100f, 60f)), font)
        val part = layout.boxes.single()
        assertTrue(part.fontSize < TextFitter.DEFAULT_MULTI_LINE_MAX)
        assertFalse(layout.overflow)
        assertEquals(text, part.runs.joinToString(" ") { it.text })
        assertTrue(part.runs.last().baseline - FontMetrics.HELVETICA_DESCENT * part.fontSize >= TextFitter.PADDING)
    }

    @Test
    fun multiLineFlowsIntoTheNextBox() {
        val text = List(30) { "line$it" }.joinToString("\n")
        val layout = TextFitter.multiLine(text, listOf(BoxSize(100f, 100f), BoxSize(100f, 100f)), font)
        val (first, second) = layout.boxes
        assertFalse(layout.overflow)
        assertEquals(first.fontSize, second.fontSize)
        assertEquals("line0", first.runs.first().text)
        assertTrue(second.runs.isNotEmpty())
        assertEquals("line29", second.runs.last().text)
    }

    @Test
    fun multiLineReportsTextThatCannotFit() {
        val layout = TextFitter.multiLine("word ".repeat(2000), listOf(BoxSize(50f, 20f)), font)
        assertTrue(layout.overflow)
        assertEquals(TextFitter.MIN_FONT_SIZE, layout.boxes.single().fontSize)
    }

    @Test
    fun sanitizerKeepsLatinAccents() {
        val text = "Élodie Dürrenmatt, è più forte: ñ ç ß œ"
        assertEquals(text, TextSanitizer.clean(text, multiLine = false, font = font))
    }

    @Test
    fun sanitizerFallsBackToTheBaseLetterOrAQuestionMark() {
        val cleaned = TextSanitizer.clean("\u0141\u00F3d\u017A \u0151 \u2212 \u4E2D", multiLine = false, font = font)
        assertEquals("L\u00F3dz o - ?", cleaned)
    }

    @Test
    fun sanitizerNormalizesLineBreaks() {
        assertEquals("a\nb\nc d", TextSanitizer.clean("a\r\nb\rc\td", multiLine = true, font = font))
        assertEquals("a b", TextSanitizer.clean("a\nb", multiLine = false, font = font))
    }

    @Test
    fun aLongNameTakesTwoLinesWhenThatMakesItLarger() {
        val name = "Wakened Dragon's Wrath Rapier"
        val box = BoxSize(76f, 18f)
        val one = TextFitter.singleLine(name, box, TextAlign.Left, font)
        val layout = TextFitter.oneOrTwoLines(name, box, TextAlign.Left, font)
        val part = layout.boxes.single()
        assertEquals(listOf("Wakened Dragon's", "Wrath Rapier"), part.runs.map { it.text })
        assertTrue(part.fontSize > one.boxes.single().fontSize)
        assertFalse(layout.overflow)

        val short = TextFitter.oneOrTwoLines("Light Rapier", box, TextAlign.Left, font)
        assertEquals(
            "Light Rapier",
            short.boxes
                .single()
                .runs
                .single()
                .text,
        )
    }
}
