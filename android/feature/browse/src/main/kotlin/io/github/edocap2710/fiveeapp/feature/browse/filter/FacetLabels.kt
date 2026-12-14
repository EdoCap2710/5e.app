package io.github.edocap2710.fiveeapp.feature.browse.filter

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption
import io.github.edocap2710.fiveeapp.core.model.facets.NumRange
import io.github.edocap2710.fiveeapp.feature.browse.R

/** Localised title of the facet [key]. */
@Composable
internal fun facetTitle(key: String): String =
    FacetLabelRes.titles[key]?.let { stringResource(it) } ?: capitalizeValue(key)

/** Localised label of one value of the facet [key] of [kind]. */
@Composable
internal fun facetValueLabel(
    kind: Kind,
    key: String,
    option: FacetOption,
): String {
    val res = FacetLabelRes.valuesOf(kind, key)?.get(option.value)
    val name = option.entryName
    return when {
        res != null -> {
            stringResource(res)
        }

        name != null && option.entrySource != null -> {
            stringResource(
                R.string.browse_entry_source,
                name,
                option.entrySource.orEmpty(),
            )
        }

        name != null -> {
            name
        }

        option.num != null && FacetLabelRes.valuesOf(kind, key) == null -> {
            numberLabel(kind, key, option.num ?: 0.0)
        }

        else -> {
            capitalizeValue(option.value)
        }
    }
}

/** Label of a number of the facet [key] of [kind]: spell level 0 is a cantrip, CR as a fraction, units. */
@Composable
internal fun numberLabel(
    kind: Kind,
    key: String,
    value: Double,
): String =
    when (key) {
        "level" -> {
            if (kind == Kind.Spell &&
                value == 0.0
            ) {
                stringResource(R.string.browse_value_cantrip)
            } else {
                formatNumber(value)
            }
        }

        "crValue" -> {
            formatChallengeRating(value)
        }

        "rangeFeet" -> {
            // Spell ranges in whole miles ("1 mile", "500 miles") are written in miles in the books too.
            if (value >= FEET_PER_MILE && value % FEET_PER_MILE == 0.0) {
                stringResource(R.string.browse_unit_miles, formatNumber(value / FEET_PER_MILE))
            } else {
                stringResource(R.string.browse_unit_feet, formatNumber(value))
            }
        }

        "speed", "darkvision" -> {
            stringResource(R.string.browse_unit_feet, formatNumber(value))
        }

        "weightLb" -> {
            stringResource(R.string.browse_unit_pounds, formatNumber(value))
        }

        "valueCp" -> {
            val (amount, coin) = coinsOf(value)
            val res =
                when (coin) {
                    Coin.Gold -> R.string.browse_unit_gold
                    Coin.Silver -> R.string.browse_unit_silver
                    Coin.Copper -> R.string.browse_unit_copper
                }
            stringResource(res, amount)
        }

        "hitDie" -> {
            "d${formatNumber(value)}"
        }

        else -> {
            formatNumber(value)
        }
    }

private const val FEET_PER_MILE = 5280.0

/** Label of a selected range of [key]: `"3 – 5"`, or a single value when both ends are equal. */
@Composable
internal fun rangeLabel(
    kind: Kind,
    key: String,
    range: NumRange,
    stops: List<Double>,
): String {
    val min = range.min ?: stops.firstOrNull()
    val max = range.max ?: stops.lastOrNull()
    return when {
        min == null || max == null -> stringResource(R.string.browse_range_any)
        min == max -> numberLabel(kind, key, min)
        else -> stringResource(R.string.browse_range, numberLabel(kind, key, min), numberLabel(kind, key, max))
    }
}
