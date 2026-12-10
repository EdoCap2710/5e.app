package io.github.edocap2710.fiveeapp.core.render

import io.github.edocap2710.fiveeapp.core.model.body.Block
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SamplesTest {
    @Test
    fun fireballBodyDecodes() {
        assertEquals(3, Samples.fireballBody.blocks.size)
    }

    @Test
    fun kitchenSinkDecodesAndCoversEveryBlockType() {
        val types =
            Samples.kitchenSink.blocks
                .map { it::class }
                .toSet()
        listOf(
            Block.Section::class,
            Block.ListBlock::class,
            Block.Table::class,
            Block.Inset::class,
            Block.Quote::class,
            Block.Rule::class,
            Block.Image::class,
        ).forEach { assertTrue("$it missing", it in types) }
    }
}
