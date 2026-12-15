package io.github.edocap2710.fiveeapp.core.data.character

import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.plainText

/**
 * The personality traits, ideals, bonds and flaws a background suggests, in the order of the book and in English like
 * the rest of the content. A list is empty when the background has no table for it.
 */
data class CharacteristicSuggestions(
    val personalityTraits: List<String> = emptyList(),
    val ideals: List<String> = emptyList(),
    val bonds: List<String> = emptyList(),
    val flaws: List<String> = emptyList(),
) {
    /** The suggestions for [field]; empty for the fields no background has a table for. */
    operator fun get(field: ProfileField): List<String> =
        when (field) {
            ProfileField.PersonalityTraits -> personalityTraits
            ProfileField.Ideals -> ideals
            ProfileField.Bonds -> bonds
            ProfileField.Flaws -> flaws
            else -> emptyList()
        }
}

/** Where the suggestions come from; main-safe. */
fun interface CharacteristicSource {
    /** What [backgroundId] suggests; nothing for an unknown background or one without tables. */
    suspend fun suggestions(backgroundId: EntryId): CharacteristicSuggestions
}

/**
 * [CharacteristicSource] over the text of the backgrounds: their tables with a die and one of the four
 * characteristics as columns.
 */
internal class BodyCharacteristicSource(
    private val entries: EntryRepository,
) : CharacteristicSource {
    override suspend fun suggestions(backgroundId: EntryId): CharacteristicSuggestions =
        entries
            .getEntry(backgroundId)
            ?.body
            ?.blocks
            ?.let(::characteristicsIn) ?: CharacteristicSuggestions()
}

/** The characteristics tables of [blocks], wherever they are. */
internal fun characteristicsIn(blocks: List<Block>): CharacteristicSuggestions {
    val rows =
        blocks
            .flatMap { it.tables() }
            .filter { it.roll != null && it.cols.size == 2 }
            .groupBy(
                keySelector = {
                    it.cols
                        .last()
                        .label
                        .plainText()
                        .trim()
                        .lowercase()
                },
                valueTransform = { table -> table.rows.mapNotNull { it.lastOrNull()?.plainText() } },
            ).mapValues { (_, tables) ->
                // One line each: a suggestion is found again in the text of its field as a line of it.
                tables.flatten().map { it.replace(Regex("\\s+"), " ").trim() }.filter(String::isNotEmpty)
            }

    fun of(vararg headings: String) = headings.firstNotNullOfOrNull { rows[it] }.orEmpty()
    return CharacteristicSuggestions(
        personalityTraits = of("personality trait", "trait"),
        ideals = of("ideal"),
        bonds = of("bond"),
        flaws = of("flaw"),
    )
}

private fun Block.tables(): List<Block.Table> =
    when (this) {
        is Block.Table -> listOf(this)
        is Block.Section -> blocks.flatMap { it.tables() }
        is Block.Inset -> blocks.flatMap { it.tables() }
        else -> emptyList()
    }
