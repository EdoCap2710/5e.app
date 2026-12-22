package io.github.edocap2710.fiveeapp.core.ui.filter

import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption
import io.github.edocap2710.fiveeapp.core.model.facets.NumRange

/** One facet of the kind with the values available under the current filter. */
data class FacetState(
    val spec: FacetSpec,
    /** Values with their entry counts, in display order; empty when the facet has no values. */
    val options: List<FacetOption> = emptyList(),
)

/**
 * [this] options in display order for [spec]: values listed in [FacetSpec.order] first, in that
 * order; then numbers ascending; then the rest by label (case-insensitive). A flag facet keeps only
 * its `true` option.
 */
fun List<FacetOption>.sortedFor(spec: FacetSpec): List<FacetOption> {
    val options = if (spec.type == FacetType.Flag) filter { it.value == FLAG_TRUE } else this
    val rank = spec.order.withIndex().associate { (index, value) -> value to index }
    return options.sortedWith(
        compareBy<FacetOption> { rank[it.value] ?: Int.MAX_VALUE }
            .thenBy { if (spec.type == FacetType.Range || it.num != null) it.num ?: Double.MAX_VALUE else 0.0 }
            .thenBy(String.CASE_INSENSITIVE_ORDER) { it.entryName ?: it.value },
    )
}

/**
 * This facet with the values of a new query. A value selected in [filter] that no row has any more (its book was
 * turned off) stays with a count of 0, so that it can be seen and taken back.
 */
fun FacetState.updated(
    found: List<FacetOption>,
    filter: EntryFilter,
): FacetState {
    val gone = filter.values[spec.key].orEmpty() - found.map { it.value }.toSet()
    val kept = gone.map { value -> options.find { it.value == value } ?: FacetOption(value, num = null, count = 0) }
    return copy(options = (found + kept.map { it.copy(count = 0) }).sortedFor(spec))
}

/** The value a flag chip selects. */
const val FLAG_TRUE = "true"

/** The distinct numbers of a range facet's options, ascending: the stops of its slider. */
fun List<FacetOption>.rangeStops(): List<Double> = mapNotNull { it.num }.distinct().sorted()

/**
 * Slider positions (indices into [stops]) of [range]: an open end sits on the first or last stop,
 * a bound between stops on the nearest stop inside the range.
 */
fun rangePositions(
    range: NumRange?,
    stops: List<Double>,
): IntRange {
    if (stops.isEmpty()) return 0..0
    val start = range?.min?.let { min -> stops.indexOfFirst { it >= min }.takeIf { it >= 0 } } ?: 0
    val end = range?.max?.let { max -> stops.indexOfLast { it <= max }.takeIf { it >= 0 } } ?: stops.lastIndex
    return start..maxOf(start, end)
}

/**
 * The range for slider [positions] over [stops]; an end on the first or last stop is left open, so
 * that entries outside the current stops (e.g. after enabling more books) are not cut off. `null`
 * when both ends are open.
 */
fun rangeOf(
    positions: IntRange,
    stops: List<Double>,
): NumRange? {
    if (stops.isEmpty()) return null
    val min = stops[positions.first.coerceIn(stops.indices)].takeIf { positions.first > 0 }
    val max = stops[positions.last.coerceIn(stops.indices)].takeIf { positions.last < stops.lastIndex }
    return if (min == null && max == null) null else NumRange(min, max)
}
