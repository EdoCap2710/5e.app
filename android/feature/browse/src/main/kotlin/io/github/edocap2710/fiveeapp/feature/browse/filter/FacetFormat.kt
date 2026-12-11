package io.github.edocap2710.fiveeapp.feature.browse.filter

import java.util.Locale

/** A number without a trailing `.0`: `3.0` → `"3"`, `2.5` → `"2.5"`. */
fun formatNumber(value: Double): String =
    if (value == Math.rint(value) && !value.isInfinite()) {
        value.toLong().toString()
    } else {
        // Shortest round-trip text; facet numbers are short decimals (weights, fractions).
        value.toString().trimEnd('0').trimEnd('.')
    }

/** A challenge rating as written in the books: `0.125` → `"1/8"`, `0.25` → `"1/4"`, `0.5` → `"1/2"`. */
fun formatChallengeRating(value: Double): String =
    when (value) {
        0.125 -> "1/8"
        0.25 -> "1/4"
        0.5 -> "1/2"
        else -> formatNumber(value)
    }

/** A coin denomination of an item value. */
enum class Coin { Gold, Silver, Copper }

/** An item value in copper pieces as the largest coin that divides it evenly (`5000` → 50 gold). */
fun coinsOf(copper: Double): Pair<String, Coin> =
    when {
        copper >= 100 && copper % 100 == 0.0 -> formatNumber(copper / 100) to Coin.Gold
        copper >= 10 && copper % 10 == 0.0 -> formatNumber(copper / 10) to Coin.Silver
        else -> formatNumber(copper) to Coin.Copper
    }

/** A stored facet value for display when the app has no translation: first letter upper-cased. */
fun capitalizeValue(value: String): String =
    value.replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.ROOT) else it.toString() }
