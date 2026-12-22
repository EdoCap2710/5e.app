package io.github.edocap2710.fiveeapp.feature.detail

import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.TableCell
import io.github.edocap2710.fiveeapp.core.model.body.plainText

/** What the chosen subclass brings to the progression table of its class. */
internal data class SubclassProgression(
    val name: String,
    /** The subclass's own table (contract §4.3: `Level`, then its columns), if it has one. */
    val table: Block.Table?,
    /** Links to its features by level. */
    val features: Map<Int, List<Inline.Link>>,
)

/**
 * Adds a subclass to the progression table of its class (contract §4.3 "Class bodies"): its features
 * join the `Features` column in bold, its columns follow those of the class under its name.
 */
internal object ClassProgression {
    private const val FEATURES = "Features"
    private const val NOTHING = "—"
    private val levelText = Regex("""^(\d+)""")

    /** Whether [block] is the table of a class or subclass: its first column is the level. */
    fun isProgression(block: Block?): Boolean =
        block is Block.Table &&
            block.cols
                .firstOrNull()
                ?.label
                ?.plainText() == "Level"

    fun merge(
        table: Block.Table,
        subclass: SubclassProgression,
    ): Block.Table {
        val featuresColumn = table.cols.indexOfFirst { it.label.plainText() == FEATURES }
        val added = subclass.table?.let(::columnsOf)
        val rows =
            table.rows.filter { it.level() != null }.map { row ->
                val level = row.level()
                row.mapIndexed { index, cell ->
                    if (index == featuresColumn) cell.withFeatures(subclass.features[level].orEmpty()) else cell
                } +
                    added
                        ?.let {
                            it.cells[level] ?: List(
                                it.count,
                            ) { TableCell(listOf(Inline.Text(NOTHING))) }
                        }.orEmpty()
            }
        val ownTitles = table.rows.firstOrNull()?.takeIf { it.level() == null }
        val titles =
            if (added == null) {
                ownTitles
            } else {
                (ownTitles ?: listOf(TableCell(emptyList(), span = table.cols.size))) + added.titles(subclass.name)
            }
        return table.copy(
            cols =
                table.cols +
                    subclass.table
                        ?.cols
                        ?.drop(1)
                        .orEmpty(),
            rows = listOfNotNull(titles) + rows,
        )
    }

    private class AddedColumns(
        val count: Int,
        /** The titles over groups of columns, such as the spell slots; null without any. */
        val titleRow: List<TableCell>?,
        val cells: Map<Int, List<TableCell>>,
    ) {
        /** A group without a title of its own goes under the [name] of the subclass. */
        fun titles(name: String): List<TableCell> {
            val nameCell = listOf(Inline.Bold(listOf(Inline.Text(name))))
            return titleRow?.map { if (it.content.isNullOrEmpty()) it.copy(content = nameCell) else it }
                ?: listOf(TableCell(nameCell, span = count))
        }
    }

    private fun columnsOf(table: Block.Table) =
        AddedColumns(
            count = table.cols.size - 1,
            titleRow =
                table.rows
                    .firstOrNull()
                    ?.takeIf { it.level() == null }
                    ?.drop(1),
            cells = table.rows.mapNotNull { row -> row.level()?.let { it to row.drop(1) } }.toMap(),
        )

    /** The level a row starts with, `3rd`; null for the row of titles. */
    private fun List<TableCell>.level(): Int? =
        firstOrNull()
            ?.content
            ?.plainText()
            ?.let { levelText.find(it) }
            ?.value
            ?.toInt()

    private fun TableCell.withFeatures(links: List<Inline.Link>): TableCell {
        if (links.isEmpty()) return this
        val own = content.orEmpty().takeUnless { it.plainText() == NOTHING }.orEmpty()
        val separator = Inline.Text(", ")
        val features = links.flatMap { listOf(separator, Inline.Bold(listOf(it))) }
        return copy(content = own + if (own.isEmpty()) features.drop(1) else features)
    }
}
