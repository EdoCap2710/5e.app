package io.github.edocap2710.fiveeapp.core.model.body

/** Plain text of a [Block] (contract §4.8), as the pipeline indexes it. */
fun Block.plainText(): String =
    when (this) {
        is Block.Paragraph -> {
            content.plainText()
        }

        is Block.Section -> {
            listOf(title.plainText(), blocks.plainText()).filter { it.isNotEmpty() }.joinToString("\n")
        }

        is Block.ListBlock -> {
            items.joinToString("\n") { item ->
                listOf(item.title.plainText(), item.blocks.plainText()).filter { it.isNotEmpty() }.joinToString(" ")
            }
        }

        is Block.Table -> {
            (
                listOf(caption.plainText()) +
                    listOf(cols.joinToString("\t") { it.label.plainText() }) +
                    rows.map { row -> row.joinToString("\t") { it.plainText() } }
            ).filter { it.isNotBlank() }.joinToString("\n")
        }

        is Block.Inset -> {
            listOf(title.plainText(), blocks.plainText()).filter { it.isNotEmpty() }.joinToString("\n")
        }

        is Block.Quote -> {
            blocks.plainText()
        }

        Block.Rule -> {
            ""
        }

        is Block.Image -> {
            title.plainText()
        }
    }

/** Plain text of consecutive blocks: one line per block, empty blocks skipped. */
fun List<Block>.plainText(): String = map { it.plainText() }.filter { it.isNotEmpty() }.joinToString("\n")

/** Plain text of a table cell: its inline content, or its nested blocks. */
fun TableCell.plainText(): String = content?.plainText() ?: blocks.orEmpty().plainText()
