package io.github.edocap2710.fiveeapp.core.model.facets

import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.RowFacts
import kotlinx.serialization.Serializable

/** What the rows of a kind's list can be ordered by; [facet] is the numeric facet behind it (contract §6.2). */
enum class SortKey(
    val facet: String?,
) {
    Name(null),
    Level(RowFacts.LEVEL),
    ChallengeRating(RowFacts.CHALLENGE_RATING),
    Rarity(RowFacts.RARITY),
    Price(RowFacts.PRICE),
    ;

    companion object {
        /** The orders offered for [kind], the usual one first. */
        fun of(kind: Kind): List<SortKey> =
            when (kind) {
                Kind.Spell, Kind.ClassFeature, Kind.SubclassFeature -> listOf(Name, Level)
                Kind.Monster -> listOf(Name, ChallengeRating)
                Kind.Item -> listOf(Name, Rarity, Price)
                else -> listOf(Name)
            }
    }
}

/** The order of a list. Rows without the number they are ordered by come last, whatever the direction. */
@Serializable
data class EntrySort(
    val key: SortKey = SortKey.Name,
    val descending: Boolean = false,
) {
    companion object {
        val ByName = EntrySort()

        /** Every order offered for [kind]: by name, then each number upwards and downwards. */
        fun of(kind: Kind): List<EntrySort> =
            SortKey.of(kind).flatMap { key ->
                if (key == SortKey.Name) listOf(ByName) else listOf(EntrySort(key), EntrySort(key, descending = true))
            }
    }
}
