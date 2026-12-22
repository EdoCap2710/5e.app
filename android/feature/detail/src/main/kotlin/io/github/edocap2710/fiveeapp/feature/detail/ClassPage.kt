package io.github.edocap2710.fiveeapp.feature.detail

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.EntryVersion
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.TableCell
import io.github.edocap2710.fiveeapp.core.model.body.plainText

/** One item of a class page body, in reading order. */
sealed interface ClassPageItem {
    /** A block of the class body, rendered as usual. */
    data class Body(
        val block: Block,
    ) : ClassPageItem

    /** The subclass selector: above the progression table ([aboveTable]) and under the `Class Features` heading. */
    data class SubclassSelector(
        val aboveTable: Boolean = false,
    ) : ClassPageItem

    /** A level where subclass features come while no subclass is chosen. */
    data class ChooseSubclass(
        val level: Int,
    ) : ClassPageItem

    /** The chosen subclass's features of [level], shown among the class features. */
    data class SubclassFeatures(
        val level: Int,
        val blocks: List<Block>,
    ) : ClassPageItem
}

/** A subclass offered by the picker: one per name among the class's visible subclasses. */
data class SubclassOption(
    val name: String,
    /** The visible versions of the subclass, preferred first; never empty. */
    val versions: List<EntryVersion>,
) {
    val id: EntryId get() = versions.first().id
}

/** The chosen subclass, as shown on the page. */
data class ChosenSubclass(
    val name: String,
    val id: EntryId,
    val source: String,
)

/** The subclass-aware body of a class page, built by [ClassLayout]. */
data class ClassPage(
    val items: List<ClassPageItem>,
    val subclasses: List<SubclassOption> = emptyList(),
    val chosen: ChosenSubclass? = null,
)

/**
 * Splits a class body (contract §4.3 "Class bodies") by level and weaves a subclass into it: class
 * features stay in level order, and at each level where subclass features come the page shows either a
 * prompt to choose a subclass or the chosen subclass's features of that level. Pure functions; the
 * levels come from the entries' `level` facets (contract §6.2), looked up by the caller.
 */
object ClassLayout {
    /** Title of the class body section listing the class features, one `lvl:1` section each. */
    const val CLASS_FEATURES = "Class Features"

    /** Title of the class body section listing the class's subclasses as links. */
    const val SUBCLASSES = "Subclasses"

    private const val CLASS_FEATURE_KIND = "classfeature"
    private const val SUBCLASS_KIND = "subclass"
    private const val SUBCLASS_FEATURE_KIND = "subclassfeature"

    /** The ids of the class features, in body order (the title link of each `Class Features` section). */
    fun classFeatureIds(classBlocks: List<Block>): List<EntryId> =
        topSection(classBlocks, CLASS_FEATURES)
            ?.blocks
            ?.mapNotNull { (it as? Block.Section)?.title?.firstLink(CLASS_FEATURE_KIND) }
            .orEmpty()

    /** The subclasses the class body lists, in body order, without duplicates. */
    fun subclassIds(classBlocks: List<Block>): List<EntryId> =
        topSection(classBlocks, SUBCLASSES)
            ?.blocks
            ?.flatMap { it.links(SUBCLASS_KIND) }
            ?.distinct()
            .orEmpty()

    /** The features a subclass body lists (the title link of each top-level section), in body order. */
    fun subclassFeatureIds(subclassBlocks: List<Block>): List<EntryId> =
        subclassBlocks.mapNotNull { (it as? Block.Section)?.title?.firstLink(SUBCLASS_FEATURE_KIND) }

    /**
     * The blocks of a subclass body by level: each top-level section titled with a link to a feature of
     * known level starts that level, other blocks follow the level before them, and the introduction (the
     * blocks before the first such section) belongs to the lowest level. Empty without any known level.
     */
    fun subclassBlocksByLevel(
        subclassBlocks: List<Block>,
        levels: Map<EntryId, Int>,
    ): Map<Int, List<Block>> {
        val levelOf: (Block) -> Int? = { block ->
            (block as? Block.Section)?.title?.firstLink(SUBCLASS_FEATURE_KIND)?.let(levels::get)
        }
        val first = subclassBlocks.mapNotNull(levelOf).minOrNull() ?: return emptyMap()
        val byLevel = sortedMapOf<Int, MutableList<Block>>()
        var current = first
        subclassBlocks.forEach { block ->
            current = levelOf(block) ?: current
            byLevel.getOrPut(current) { mutableListOf() } += block
        }
        return byLevel
    }

    /** One picker option per subclass name (ASCII case ignored), merging the versions of the rows, by name. */
    fun subclassOptions(rows: List<EntrySummary>): List<SubclassOption> =
        rows
            .groupBy { it.name.lowercase() }
            .filterValues { sameName -> sameName.any { it.versions.isNotEmpty() } }
            .map { (_, sameName) ->
                SubclassOption(
                    name = sameName.first().name,
                    versions = sameName.flatMap { it.versions },
                )
            }.sortedBy { it.name.lowercase() }

    /**
     * The class page items: the class body with its `Class Features` section split into one item per
     * feature, the [ClassPageItem.SubclassSelector] under its heading, and at each of [subclassLevels]
     * (after the class features of that level, before the first feature of a higher level) the chosen
     * subclass's features of that level from [chosen], or a [ClassPageItem.ChooseSubclass] prompt when
     * [chosen] is `null`. A feature whose level is unknown stays where it is. Without subclass levels, or without a
     * `Class Features` section, the body is unchanged.
     *
     * The progression table that opens the body has a selector above it, and takes in what the subclass
     * called [chosenName] gains ([ClassProgression]); its own table is then not repeated among its features.
     */
    fun build(
        classBlocks: List<Block>,
        featureLevels: Map<EntryId, Int>,
        subclassLevels: Set<Int>,
        chosen: Map<Int, List<Block>>?,
        chosenName: String = "",
    ): List<ClassPageItem> {
        val index = classBlocks.indexOfFirst { it.isTopSection(CLASS_FEATURES) }
        if (index < 0 || subclassLevels.isEmpty()) return classBlocks.map(ClassPageItem::Body)
        val features = classBlocks[index] as Block.Section
        val table = classBlocks.first().takeIf(ClassProgression::isProgression) as Block.Table?
        val subclass = chosen?.takeIf { table != null }?.let { progressionOf(chosenName, it) }
        val shown = if (subclass?.table == null) chosen else chosen.mapValues { (_, blocks) -> blocks - subclass.table }
        val pending = (subclassLevels + chosen?.keys.orEmpty()).sorted().toMutableList()
        val items = mutableListOf<ClassPageItem>()
        if (table != null) {
            items += ClassPageItem.SubclassSelector(aboveTable = true)
            items += ClassPageItem.Body(subclass?.let { ClassProgression.merge(table, it) } ?: table)
        }
        classBlocks.take(index).drop(if (table == null) 0 else 1).mapTo(items, ClassPageItem::Body)
        items += ClassPageItem.Body(features.copy(blocks = emptyList()))
        items += ClassPageItem.SubclassSelector()

        fun flushUpTo(level: Int) {
            while (pending.isNotEmpty() && pending.first() <= level) {
                slot(pending.removeAt(0), shown)?.let(items::add)
            }
        }
        features.blocks.forEach { block ->
            val level = (block as? Block.Section)?.title?.firstLink(CLASS_FEATURE_KIND)?.let(featureLevels::get)
            if (level != null) flushUpTo(level - 1)
            items += ClassPageItem.Body(block)
        }
        flushUpTo(Int.MAX_VALUE)
        classBlocks.drop(index + 1).mapTo(items, ClassPageItem::Body)
        return items
    }

    /** What the subclass adds to the class table: the table that opens its body and its features' links. */
    private fun progressionOf(
        name: String,
        blocksByLevel: Map<Int, List<Block>>,
    ) = SubclassProgression(
        name = name,
        table =
            blocksByLevel
                .minByOrNull { it.key }
                ?.value
                ?.firstOrNull()
                .takeIf(ClassProgression::isProgression)
                as Block.Table?,
        features =
            blocksByLevel.mapValues { (_, blocks) ->
                blocks.mapNotNull { (it as? Block.Section)?.title?.firstLinkSpan(SUBCLASS_FEATURE_KIND)?.unprefixed() }
            },
    )

    /** The link without the `Level 3: ` its title starts with: the row of the table says it. */
    private fun Inline.Link.unprefixed(): Inline.Link {
        val first = content.firstOrNull() as? Inline.Text ?: return this
        return copy(content = listOf(Inline.Text(first.value.replace(levelPrefix, ""))) + content.drop(1))
    }

    private val levelPrefix = Regex("""^Level \d+: """)

    private fun slot(
        level: Int,
        chosen: Map<Int, List<Block>>?,
    ): ClassPageItem? =
        when {
            chosen == null -> ClassPageItem.ChooseSubclass(level)
            chosen[level].isNullOrEmpty() -> null
            else -> ClassPageItem.SubclassFeatures(level, chosen.getValue(level))
        }

    private fun topSection(
        blocks: List<Block>,
        title: String,
    ): Block.Section? = blocks.firstOrNull { it.isTopSection(title) } as? Block.Section

    private fun Block.isTopSection(title: String): Boolean = this is Block.Section && this.title.plainText() == title

    /** The id of the first link to an entry of [kind] in these spans, searching nested spans too. */
    private fun List<Inline>.firstLink(kind: String): EntryId? = firstLinkSpan(kind)?.id

    private fun List<Inline>.firstLinkSpan(kind: String): Inline.Link? {
        forEach { span ->
            if (span is Inline.Link && span.kind == kind) return span
            if (span is Inline.Span) span.content.firstLinkSpan(kind)?.let { return it }
        }
        return null
    }

    private fun List<Inline>.links(kind: String): List<EntryId> =
        flatMap { span ->
            when {
                span is Inline.Link && span.kind == kind -> listOf(span.id)
                span is Inline.Span -> span.content.links(kind)
                else -> emptyList()
            }
        }

    /** Every link to an entry of [kind] in this block and the blocks it contains. */
    private fun Block.links(kind: String): List<EntryId> =
        when (this) {
            is Block.Paragraph -> {
                content.links(kind)
            }

            is Block.Section -> {
                title.links(kind) + blocks.flatMap { it.links(kind) }
            }

            is Block.ListBlock -> {
                items.flatMap { item ->
                    item.title.links(kind) +
                        item.blocks.flatMap { it.links(kind) }
                }
            }

            is Block.Table -> {
                rows.flatten().flatMap { it.links(kind) }
            }

            is Block.Inset -> {
                title.links(kind) + blocks.flatMap { it.links(kind) }
            }

            is Block.Quote -> {
                blocks.flatMap { it.links(kind) }
            }

            Block.Rule, is Block.Image -> {
                emptyList()
            }
        }

    private fun TableCell.links(kind: String): List<EntryId> =
        content?.links(kind) ?: blocks.orEmpty().flatMap { it.links(kind) }
}
