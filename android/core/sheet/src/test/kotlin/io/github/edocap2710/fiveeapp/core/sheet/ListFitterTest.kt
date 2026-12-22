package io.github.edocap2710.fiveeapp.core.sheet

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ListFitterTest {
    /** Wider than the regular font, as bold is. */
    private val bold =
        object : FontMetrics by FakeFont {
            override fun width(text: String) = text.length * BOLD_ADVANCE
        }
    private val fitter = ListFitter(FakeFont, bold)

    private fun items(count: Int) = List(count) { SheetLine.Item("Item $it") }

    private fun BoxLayout.starts() = runs.filter { it.text == "•" }

    @Test
    fun entriesHaveABulletAndIndentTheirFurtherLines() {
        val list = SheetList(listOf(SheetLine.Item("aaaa bbbb cccc dddd eeee"), SheetLine.Item("ffff")))
        val layout = fitter.fit(list, listOf(BoxSize(64f, 100f)))

        val runs = layout.boxes.single().runs
        assertEquals(listOf("•", "aaaa bbbb", "cccc dddd", "eeee", "•", "ffff"), runs.map { it.text })
        val (bullets, words) = runs.partition { it.text == "•" }
        assertEquals(1, bullets.map { it.x }.distinct().size)
        assertEquals(1, words.map { it.x }.distinct().size)
        assertTrue(words.first().x > bullets.first().x)
        assertEquals("• aaaa bbbb cccc dddd eeee\n• ffff", layout.texts.single())
    }

    @Test
    fun aLabelIsBoldAndTheRestFollowsOnItsLine() {
        val list = SheetList(listOf(SheetLine.Item("Light, Medium", label = "Armor")))
        val (bullet, label, rest) =
            fitter
                .fit(list, listOf(BoxSize(200f, 50f)))
                .boxes
                .single()
                .runs
        assertEquals(
            listOf("•" to false, "Armor:" to true, "Light, Medium" to false),
            listOf(bullet, label, rest).map {
                it.text to
                    it.bold
            },
        )
        assertEquals(label.baseline, rest.baseline)
        assertTrue(rest.x > label.x + bold.width("Armor:"))
        assertEquals("Armor: Light, Medium", list.text)
    }

    @Test
    fun aHeadingHasRoomAboveExceptAtTheTop() {
        val lines = listOf(SheetLine.Heading("ONE"), SheetLine.Item("a"), SheetLine.Heading("TWO"), SheetLine.Item("b"))
        val box = BoxSize(100f, 100f)
        val layout = fitter.fit(SheetList(lines), listOf(box)).boxes.single()
        val baselines = layout.runs.filter { it.text != "•" }.map { it.baseline }
        val (afterHeading, beforeHeading) = baselines.zipWithNext { above, below -> above - below }
        assertTrue(beforeHeading > afterHeading)
        assertEquals(box.height - TextFitter.PADDING - FakeFont.ascent * layout.fontSize, baselines.first(), 0.01f)
        assertEquals(listOf("ONE", "TWO"), layout.runs.filter { it.bold }.map { it.text })
    }

    @Test
    fun aHeadingIsNotLeftBehindByItsEntries() {
        // Nine lines of size 9 fit in a box: the second heading would be the last one of the first box.
        val box = BoxSize(100f, 97f)
        val lines = items(8) + SheetLine.Heading("NEXT") + items(3)
        val layout = fitter.fit(SheetList(lines), listOf(box, box))

        assertEquals(TextFitter.DEFAULT_MULTI_LINE_MAX, layout.boxes.first().fontSize)
        assertTrue(layout.texts[0].endsWith("Item 7"))
        assertTrue(layout.texts[1].startsWith("NEXT\n• Item 0"))
    }

    @Test
    fun aShortEntryIsNotTornBetweenBoxesButALongOneIs() {
        val box = BoxSize(64f, 97f)
        val short = SheetList(items(8) + SheetLine.Item("aaaa bbbb cccc dddd eeee"))
        assertTrue(fitter.fit(short, listOf(box, box)).texts[1].startsWith("• aaaa bbbb"))

        val long = SheetList(items(6) + SheetLine.Item(List(16) { "word" }.joinToString(" ")))
        val texts = fitter.fit(long, listOf(box, box)).texts
        assertTrue(texts[0].endsWith("word"))
        assertTrue(texts[1].startsWith("word"))
    }

    @Test
    fun manyShortEntriesTakeTwoColumns() {
        val box = BoxSize(180f, 160f)
        val few = fitter.fit(SheetList(items(10)), listOf(box)).boxes.single()
        assertEquals(
            1,
            few
                .starts()
                .map { it.x }
                .distinct()
                .size,
        )

        val many = fitter.fit(SheetList(items(28)), listOf(box))
        val layout = many.boxes.single()
        assertEquals(
            2,
            layout
                .starts()
                .map { it.x }
                .distinct()
                .size,
        )
        assertEquals(28, layout.starts().size)
        assertTrue(layout.fontSize >= 7f)
        assertFalse(many.overflow)
        assertTrue(layout.runs.all { it.x + FakeFont.width(it.text) * layout.fontSize <= box.width })
    }

    @Test
    fun runningTextReplacesAListTooSmallToRead() {
        val entries = List(70) { SheetLine.Item("It $it") }
        val compact = entries.joinToString { it.text }
        val box = listOf(BoxSize(115f, 120f))
        val list = fitter.fit(SheetList(entries), box)
        val text = fitter.fit(SheetList(entries, compact), box)

        assertTrue(text.boxes.single().fontSize > list.boxes.single().fontSize || list.overflow)
        assertEquals(compact, text.texts.single())
        assertFalse(text.overflow)
        assertTrue(
            text.boxes
                .single()
                .starts()
                .isEmpty(),
        )
    }

    @Test
    fun whatDoesNotFitIsCutButStaysInTheValue() {
        val list = SheetList(items(500))
        val layout = fitter.fit(list, listOf(BoxSize(60f, 40f)))
        assertTrue(layout.overflow)
        assertEquals(TextFitter.MIN_FONT_SIZE, layout.boxes.single().fontSize)
        assertEquals(list.text, layout.texts.single())
    }

    @Test
    fun aWordLongerThanTheLineIsBroken() {
        val word = "x".repeat(60)
        val box = BoxSize(64f, 200f)
        val layout = fitter.fit(SheetList(listOf(SheetLine.Item(word))), listOf(box)).boxes.single()
        val parts = layout.runs.filter { it.text != "•" }
        assertEquals(word, parts.joinToString("") { it.text })
        assertTrue(
            parts.all {
                it.x + FakeFont.width(it.text) * layout.fontSize <=
                    box.width - TextFitter.PADDING + 0.01f
            },
        )
    }

    private companion object {
        const val BOLD_ADVANCE = 0.55f
    }
}
