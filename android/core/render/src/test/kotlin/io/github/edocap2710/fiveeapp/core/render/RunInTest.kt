package io.github.edocap2710.fiveeapp.core.render

import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RunInTest {
    private fun text(value: String) = Inline.Text(value)

    private fun paragraph(value: String) = Block.Paragraph(listOf(text(value)))

    @Test
    fun titleGetsAPeriodAndASpace() {
        assertEquals("Multiattack. ", runInTitle(listOf(text("Multiattack"))).plainText())
    }

    @Test
    fun titleEndingInPunctuationKeepsIt() {
        listOf("Hit:", "Done!", "Why?", "End.").forEach {
            assertEquals("$it ", runInTitle(listOf(text(it))).plainText())
        }
    }

    @Test
    fun titleAlreadyEndingInASpaceGetsNoSecondOne() {
        assertEquals("Hit: ", runInTitle(listOf(text("Hit: "))).plainText())
    }

    @Test
    fun runInTitleIsBoldItalic() {
        val bold = runInTitle(listOf(text("Name"))).first() as Inline.Bold
        assertTrue(bold.content.single() is Inline.Italic)
    }

    @Test
    fun blankTitleProducesNothing() {
        assertTrue(runInTitle(emptyList()).isEmpty())
        assertTrue(runInTitle(listOf(text("  "))).isEmpty())
    }

    @Test
    fun titleJoinsTheFirstParagraph() {
        val blocks = listOf(paragraph("Body."), paragraph("More.")).withRunInTitle(listOf(text("Title")))
        assertEquals(2, blocks.size)
        assertEquals("Title. Body.", (blocks[0] as Block.Paragraph).content.plainText())
        assertEquals("More.", (blocks[1] as Block.Paragraph).content.plainText())
    }

    @Test
    fun titleBecomesItsOwnParagraphBeforeANonParagraph() {
        val list = Block.ListBlock()
        val blocks = listOf<Block>(list).withRunInTitle(listOf(text("Title")))
        assertEquals(2, blocks.size)
        assertEquals("Title. ", (blocks[0] as Block.Paragraph).content.plainText())
        assertSame(list, blocks[1])
    }

    @Test
    fun noTitleLeavesTheBlocksAlone() {
        val blocks = listOf(paragraph("Body."))
        assertSame(blocks, blocks.withRunInTitle(emptyList()))
    }
}
