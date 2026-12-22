package io.github.edocap2710.fiveeapp.core.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.RowFacts
import io.github.edocap2710.fiveeapp.core.model.facets.SortKey
import io.github.edocap2710.fiveeapp.core.ui.filter.FacetCatalog
import io.github.edocap2710.fiveeapp.core.ui.filter.FacetLabelRes
import io.github.edocap2710.fiveeapp.core.ui.filter.formatChallengeRating
import io.github.edocap2710.fiveeapp.core.ui.filter.numberLabel

/**
 * The second line of a list row: the subtitle (a kind placeholder becomes the localised kind label) with what is
 * asked for at the table around it: the challenge rating of a monster, the casting time of a spell and whether it
 * takes concentration, the price of an item.
 */
@Composable
fun EntrySummary.subtitleLabel(): String? {
    val written = subtitle?.let { if (kind.isPlaceholderSubtitle(it)) kind.label() else it }
    val parts =
        when (kind) {
            Kind.Monster -> listOf(factLabel(SortKey.ChallengeRating), written)
            Kind.Spell -> listOf(written) + castingLabels(written.orEmpty())
            Kind.Item -> listOf(written, factLabel(SortKey.Price))
            else -> listOf(written)
        }
    return parts.filterNotNull().joinToString(stringResource(R.string.row_separator)).ifEmpty { null }
}

/** The number a list is ordered by, as a row shows it ("CR 1/4", "Level 3", "15 gp"); `null` without one. */
@Composable
private fun EntrySummary.factLabel(key: SortKey): String? {
    val facet = key.facet ?: return null
    val number = number(facet) ?: return null
    return when (key) {
        SortKey.Name -> {
            null
        }

        SortKey.Level -> {
            val level = numberLabel(kind, facet, number)
            if (kind == Kind.Spell && number == 0.0) level else stringResource(R.string.row_level, level)
        }

        SortKey.ChallengeRating -> {
            stringResource(R.string.row_challenge_rating, formatChallengeRating(number))
        }

        SortKey.Rarity -> {
            val rarity = FacetCatalog.rarities.getOrNull(number.toInt())
            FacetLabelRes.valuesOf(kind, "rarity")?.get(rarity)?.let { stringResource(it) }
        }

        SortKey.Price -> {
            numberLabel(kind, facet, number)
        }
    }
}

/** Where a row is in a list ordered by [key]: the first letter of the name, or the number. */
@Composable
fun EntrySummary.placeLabel(key: SortKey): String =
    if (key == SortKey.Name) {
        name.firstOrNull { it.isLetterOrDigit() }?.takeIf { it.isLetter() }?.uppercase() ?: "#"
    } else {
        factLabel(key) ?: stringResource(R.string.row_no_number)
    }

@Composable
private fun EntrySummary.castingLabels(written: String): List<String> {
    val times = facts[RowFacts.CASTING_TIME].orEmpty()
    return listOfNotNull(
        castingTimes.mapNotNull { (time, label) -> if (time in times) stringResource(label) else null }.firstOrNull(),
        stringResource(R.string.filter_facet_concentration).takeIf { RowFacts.CONCENTRATION in facts },
        // The 2014 subtitles already say it: "1st-level abjuration (ritual)".
        stringResource(R.string.filter_facet_ritual)
            .takeIf { RowFacts.RITUAL in facts && !written.contains("ritual", ignoreCase = true) },
    )
}

/** Quickest first: a spell with two casting times shows the one that matters in a fight. */
private val castingTimes =
    listOf(
        "bonus" to R.string.filter_value_time_bonus,
        "reaction" to R.string.filter_value_time_reaction,
        "action" to R.string.filter_value_time_action,
        "minute" to R.string.row_cast_minutes,
        "hour" to R.string.row_cast_hours,
    )
