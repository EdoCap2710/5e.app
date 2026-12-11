package io.github.edocap2710.fiveeapp.feature.detail

import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.ListItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PreviewBlocksTest {
    private fun paragraph(
        length: Int,
        tag: String = "x",
    ) = Block.Paragraph(listOf(Inline.Text(tag.repeat(length))))

    @Test
    fun shortBodyIsKeptWhole() {
        val blocks = listOf(paragraph(100), paragraph(100))

        val preview = previewBlocks(blocks, budget = 500)

        assertEquals(blocks, preview.blocks)
        assertFalse(preview.truncated)
    }

    @Test
    fun longBodyIsCutAfterTheBlockThatExceedsTheBudget() {
        val blocks = List(10) { paragraph(100) }

        val preview = previewBlocks(blocks, budget = 250)

        assertEquals(3, preview.blocks.size)
        assertTrue(preview.truncated)
    }

    @Test
    fun aSingleHugeParagraphIsStillShownWhole() {
        val blocks = listOf(paragraph(5_000))

        val preview = previewBlocks(blocks, budget = 100)

        assertEquals(blocks, preview.blocks)
        assertFalse(preview.truncated)
    }

    @Test
    fun aHugeSectionIsCutInside() {
        val section = Block.Section(title = listOf(Inline.Text("Fighter")), blocks = List(50) { paragraph(100) })

        val preview = previewBlocks(listOf(section, paragraph(10)), budget = 350)

        val cut = preview.blocks.single() as Block.Section
        assertEquals(4, cut.blocks.size)
        assertEquals(section.title, cut.title)
        assertTrue(preview.truncated)
    }

    @Test
    fun listsAndTablesAreCutByItemsAndRows() {
        val list = Block.ListBlock(items = List(30) { ListItem(blocks = listOf(paragraph(100))) })

        val cut = previewBlocks(listOf(list), budget = 350).blocks.single() as Block.ListBlock

        assertEquals(3, cut.items.size)
    }

    @Test
    fun emptyBodyIsNotTruncated() {
        val preview = previewBlocks(emptyList())

        assertTrue(preview.blocks.isEmpty())
        assertFalse(preview.truncated)
    }
}
