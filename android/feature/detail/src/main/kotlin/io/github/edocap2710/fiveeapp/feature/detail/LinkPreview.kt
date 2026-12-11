package io.github.edocap2710.fiveeapp.feature.detail

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.plainText

/** One page of the link preview sheet: the entry a tapped link resolved to, cut down to its start. */
data class PreviewPage(
    /** The entry to open from the sheet: the link target resolved per contract §2.6. */
    val entryId: EntryId,
    val content: DetailContent,
    /** True when [content] shows only the start of the body. */
    val truncated: Boolean = false,
    /** The entry's book is turned off in the settings: the sheet says so, but it still opens. */
    val sourceDisabled: Boolean = false,
)

/**
 * The link preview sheet: a stack of pages, because a link tapped inside the sheet opens in the same
 * sheet and the back arrow returns to the previous page.
 */
data class LinkPreview(
    val pages: List<PreviewPage>,
) {
    val current: PreviewPage get() = pages.last()

    val canGoBack: Boolean get() = pages.size > 1
}

/** The start of a body, and whether anything was left out. */
internal data class BodyPreview(
    val blocks: List<Block>,
    val truncated: Boolean,
)

/** Plain-text characters of body shown in a preview before it is cut. */
internal const val PREVIEW_CHAR_BUDGET = 1_500

/**
 * Cuts [blocks] down to roughly [budget] characters of text, so that the preview of a class or a long
 * table stays light. Whole blocks are kept; containers (sections, insets, quotes), lists and tables are
 * cut inside, so that a body that is one huge section still previews its first paragraphs. A block that
 * does not fit is included whole when it is a leaf such as a paragraph, so the preview never ends mid-sentence.
 */
internal fun previewBlocks(
    blocks: List<Block>,
    budget: Int = PREVIEW_CHAR_BUDGET,
): BodyPreview {
    val trimmer = BlockTrimmer(budget)
    val trimmed = trimmer.trim(blocks)
    return BodyPreview(trimmed, trimmer.truncated)
}

private class BlockTrimmer(
    var remaining: Int,
) {
    var truncated = false

    fun trim(blocks: List<Block>): List<Block> {
        val out = mutableListOf<Block>()
        for ((index, block) in blocks.withIndex()) {
            if (remaining <= 0) {
                truncated = true
                break
            }
            val cost = block.plainText().length
            if (cost <= remaining) {
                out += block
                remaining -= cost
            } else {
                out += trimBlock(block)
                remaining = 0
                if (index < blocks.lastIndex) truncated = true
            }
        }
        return out
    }

    /** A block that is larger than what is left of the budget. */
    private fun trimBlock(block: Block): Block =
        when (block) {
            is Block.Section -> {
                block.copy(blocks = trim(block.blocks))
            }

            is Block.Inset -> {
                block.copy(blocks = trim(block.blocks))
            }

            is Block.Quote -> {
                block.copy(blocks = trim(block.blocks))
            }

            is Block.ListBlock -> {
                block.copy(
                    items =
                        takeWithinBudget(block.items) {
                            it.blocks.plainText().length +
                                it.title.plainText().length
                        },
                )
            }

            is Block.Table -> {
                block.copy(rows = takeWithinBudget(block.rows) { row -> row.sumOf { it.plainText().length } })
            }

            else -> {
                block
            }
        }

    /** The leading elements that fit; at least one, so that the block does not become empty. */
    private fun <T> takeWithinBudget(
        items: List<T>,
        cost: (T) -> Int,
    ): List<T> {
        var used = 0
        val kept =
            items.takeWhile { item ->
                val fits = used == 0 || used + cost(item) <= remaining
                used += cost(item)
                fits
            }
        if (kept.size < items.size) truncated = true
        return kept
    }
}
