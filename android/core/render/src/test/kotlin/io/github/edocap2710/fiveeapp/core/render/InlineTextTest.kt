package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InlineTextTest {
    private val styles = InlineStyles()

    private fun build(
        vararg content: Inline,
        callbacks: RenderCallbacks = RenderCallbacks(),
    ) = buildInline(content.toList(), styles, callbacks)

    private fun text(value: String) = Inline.Text(value)

    @Test
    fun concatenatesTextOfNestedSpans() {
        val result = build(text("a "), Inline.Bold(listOf(text("b "), Inline.Italic(listOf(text("c"))))), text(" d"))
        assertEquals("a b c d", result.text)
    }

    @Test
    fun boldAndItalicStylesCoverTheirContentOnly() {
        val result = build(text("x "), Inline.Bold(listOf(text("bold"))), text(" "), Inline.Italic(listOf(text("it"))))
        val bold = result.spanStyles.single { it.item.fontWeight == FontWeight.Bold }
        assertEquals("bold", result.text.substring(bold.start, bold.end))
        val italic = result.spanStyles.single { it.item.fontStyle == FontStyle.Italic }
        assertEquals("it", result.text.substring(italic.start, italic.end))
    }

    @Test
    fun underlineStrikeSuperscriptAndSubscriptMapToSpanStyles() {
        val result =
            build(
                Inline.Underline(listOf(text("u"))),
                Inline.Strike(listOf(text("s"))),
                Inline.Superscript(listOf(text("p"))),
                Inline.Subscript(listOf(text("b"))),
            )
        val decorations = result.spanStyles.mapNotNull { it.item.textDecoration }
        assertTrue(TextDecoration.Underline in decorations)
        assertTrue(TextDecoration.LineThrough in decorations)
        val shifts = result.spanStyles.mapNotNull { it.item.baselineShift }
        assertEquals(listOf(BaselineShift.Superscript, BaselineShift.Subscript), shifts)
    }

    @Test
    fun codeUsesTheCodeStyle() {
        val result = build(Inline.Code(listOf(text("x = 1"))))
        assertEquals(styles.code, result.spanStyles.single().item)
    }

    @Test
    fun smallCapsUppercasesLowercaseLettersAtReducedSize() {
        val result = build(Inline.SmallCaps(listOf(text("Hit points 5"))))
        assertEquals("HIT POINTS 5", result.text)
        // "it", "points" are shrunk; "H" and the digit are not.
        val shrunk = result.spanStyles.map { result.text.substring(it.start, it.end) }
        assertEquals(listOf("IT", "POINTS"), shrunk)
    }

    @Test
    fun internalLinkReportsItsEntryId() {
        var clicked: EntryId? = null
        val id = EntryId("variantrule:sphere [area of effect]|xphb")
        val result =
            build(
                text("a "),
                Inline.Link("variantrule", id, listOf(text("Sphere"))),
                callbacks = RenderCallbacks(onLinkClick = { clicked = it }),
            )
        val link = result.getLinkAnnotations(0, result.length).single()
        assertEquals("Sphere", result.text.substring(link.start, link.end))
        val annotation = link.item as LinkAnnotation.Clickable
        assertEquals(LINK_TAG_PREFIX + id.value, annotation.tag)
        annotation.linkInteractionListener!!.onClick(annotation)
        assertEquals(id, clicked)
    }

    @Test
    fun rollableDiceReportsItsExpressionAndSpan() {
        var expression: String? = null
        var span: Inline.Dice? = null
        val dice = Inline.Dice(listOf(text("2d6 × 1,000")), expression = "2d6", multiplier = 1000)
        val result =
            build(
                text("Roll "),
                dice,
                callbacks = RenderCallbacks(onDiceClick = { expression = it }, onDiceSpanClick = { span = it }),
            )
        val link = result.getLinkAnnotations(0, result.length).single()
        assertEquals("2d6 × 1,000", result.text.substring(link.start, link.end))
        val annotation = link.item as LinkAnnotation.Clickable
        assertEquals(DICE_TAG_PREFIX + "2d6", annotation.tag)
        annotation.linkInteractionListener!!.onClick(annotation)
        assertEquals("2d6", expression)
        assertEquals(dice, span)
    }

    @Test
    fun diceWithoutExpressionIsPlainText() {
        val result = build(Inline.Dice(listOf(text("1d6 + PB"))))
        assertEquals("1d6 + PB", result.text)
        assertTrue(result.getLinkAnnotations(0, result.length).isEmpty())
    }

    @Test
    fun externalLinkOpensOnlyHttpUrls() {
        var opened: String? = null
        val callbacks = RenderCallbacks(onUrlClick = { opened = it })
        val web = build(Inline.ExternalLink("https://example.com", listOf(text("site"))), callbacks = callbacks)
        val annotation = web.getLinkAnnotations(0, web.length).single().item as LinkAnnotation.Clickable
        annotation.linkInteractionListener!!.onClick(annotation)
        assertEquals("https://example.com", opened)

        val unsafe = build(Inline.ExternalLink("javascript:alert(1)", listOf(text("evil"))), callbacks = callbacks)
        assertEquals("evil", unsafe.text)
        assertTrue(unsafe.getLinkAnnotations(0, unsafe.length).isEmpty())
    }

    @Test
    fun linkInsideBoldKeepsBothStyleAndAnnotation() {
        val link = Inline.Link("spell", EntryId("spell:fireball|xphb"), listOf(text("fireball")))
        val result = build(Inline.Bold(listOf(link)))
        assertEquals(1, result.getLinkAnnotations(0, result.length).size)
        assertEquals(
            FontWeight.Bold,
            result.spanStyles
                .single { it.item.fontWeight != null }
                .item.fontWeight,
        )
    }

    @Test
    fun fireballBodyBuildsWithItsLinkAndDice() {
        val paragraph = Samples.fireballBody.blocks.first() as Block.Paragraph
        val result = buildInline(paragraph.content, styles, RenderCallbacks())
        val tags = result.getLinkAnnotations(0, result.length).map { (it.item as LinkAnnotation.Clickable).tag }
        assertEquals(listOf("link:variantrule:sphere [area of effect]|xphb", "dice:8d6"), tags)
    }

    @Test
    fun formatStyledKeepsArgumentsInPlace() {
        val by = buildInline(listOf(Inline.Bold(listOf(text("Bard")))), styles, RenderCallbacks())
        val from = buildInline(listOf(text("Songs")), styles, RenderCallbacks())
        val result = formatStyled("— %1\$s, %2\$s", by, from)
        assertEquals("— Bard, Songs", result.text)
        assertEquals(1, result.spanStyles.size)
        assertEquals(2, result.spanStyles.single().start)
    }

    @Test
    fun formatStyledDropsUnknownPlaceholders() {
        assertEquals("a b", formatStyled("a %3\$" + "sb").text)
    }

    @Test
    fun diceArePlainTextWhereNothingCanRollThem() {
        val callbacks = RenderCallbacks(rollableDice = false)
        val dice = Inline.Dice(listOf(text("2d6 fire")), expression = "2d6")
        val result = build(text("Take "), dice, text(" or "), Inline.Dice(emptyList(), "1d4"), callbacks = callbacks)
        assertEquals("Take 2d6 fire or 1d4", result.text)
        assertTrue(result.getLinkAnnotations(0, result.length).isEmpty())
    }
}
