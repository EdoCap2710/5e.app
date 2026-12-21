package io.github.edocap2710.fiveeapp.core.data.character

import io.github.edocap2710.fiveeapp.core.data.rules.RulesSource
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.rules.BackgroundRules
import io.github.edocap2710.fiveeapp.core.model.rules.CharacteristicTables
import io.github.edocap2710.fiveeapp.core.model.rules.decodeRules

/** A text a background suggests; [alignment] (`Lawful`, `Any`) says which characters an ideal suits. */
data class CharacteristicSuggestion(
    val text: String,
    val alignment: String? = null,
)

/**
 * The personality traits, ideals, bonds and flaws a background suggests, in the order of the book and in English like
 * the rest of the content. A list is empty when the background has no table for it.
 */
data class CharacteristicSuggestions(
    val personalityTraits: List<CharacteristicSuggestion> = emptyList(),
    val ideals: List<CharacteristicSuggestion> = emptyList(),
    val bonds: List<CharacteristicSuggestion> = emptyList(),
    val flaws: List<CharacteristicSuggestion> = emptyList(),
) {
    /** The suggestions for [field]; empty for the fields no background has a table for. */
    operator fun get(field: ProfileField): List<CharacteristicSuggestion> =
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

/** [CharacteristicSource] over the rules data of the backgrounds (contract §11.6). */
internal class RulesCharacteristicSource(
    private val rules: RulesSource,
) : CharacteristicSource {
    override suspend fun suggestions(backgroundId: EntryId): CharacteristicSuggestions {
        val tables = tablesOf(backgroundId)
        // The background it names always has tables of its own.
        return (tables?.tablesOf?.let { tablesOf(EntryId(it)) } ?: tables)?.toSuggestions()
            ?: CharacteristicSuggestions()
    }

    private suspend fun tablesOf(id: EntryId): CharacteristicTables? =
        rules.entries(listOf(id))[id]?.rules?.let { decodeRules<BackgroundRules>(it).characteristics }

    private fun CharacteristicTables.toSuggestions() =
        CharacteristicSuggestions(
            personalityTraits = personalityTraits.map(::CharacteristicSuggestion),
            ideals =
                ideals.map { ideal ->
                    CharacteristicSuggestion(ideal.text, ideal.alignment?.replaceFirstChar(Char::titlecase))
                },
            bonds = bonds.map(::CharacteristicSuggestion),
            flaws = flaws.map(::CharacteristicSuggestion),
        )
}
