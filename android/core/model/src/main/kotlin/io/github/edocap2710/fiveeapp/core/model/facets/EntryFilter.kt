package io.github.edocap2710.fiveeapp.core.model.facets

import kotlinx.serialization.Serializable

/**
 * A filter on the facets of a kind's entries (contract §6.1). Keys are §6 facet keys.
 *
 * An entry matches when, for every key of [values], it has at least one of the selected values
 * (values of one key are alternatives, keys combine with AND), and for every key of [ranges] it has
 * a number inside the range. Booleans are selected as the values `"true"` / `"false"`.
 */
@Serializable
data class EntryFilter(
    val values: Map<String, Set<String>> = emptyMap(),
    val ranges: Map<String, NumRange> = emptyMap(),
    /** Words the name has to contain, in any order and case; a list with it has the shortest names first. */
    val name: String = "",
) {
    /** True without conditions on facets, whatever the [name]. */
    val isEmpty: Boolean get() = values.isEmpty() && ranges.isEmpty()

    /** Facet keys with an active condition; the count shown on the filter badge. */
    val activeKeys: Set<String> get() = values.keys + ranges.keys

    /** [value] of [key] selected or unselected; an emptied key is dropped. */
    fun toggle(
        key: String,
        value: String,
    ): EntryFilter {
        val current = values[key].orEmpty()
        val next = if (value in current) current - value else current + value
        return copy(values = if (next.isEmpty()) values - key else values + (key to next))
    }

    /** Replaces the range of [key]; `null` (or a range open at both ends) removes it. */
    fun withRange(
        key: String,
        range: NumRange?,
    ): EntryFilter =
        copy(
            ranges = if (range == null || range.isUnbounded) ranges - key else ranges + (key to range),
        )

    /** The same filter without any condition on [key]. */
    fun without(key: String): EntryFilter = copy(values = values - key, ranges = ranges - key)

    companion object {
        val None = EntryFilter()
    }
}

/** An inclusive numeric range; a `null` end is open. */
@Serializable
data class NumRange(
    val min: Double? = null,
    val max: Double? = null,
) {
    val isUnbounded: Boolean get() = min == null && max == null
}

/** One selectable value of a facet with the number of entries that have it. */
data class FacetOption(
    /** The `entry_facet.value` text. */
    val value: String,
    /** The `entry_facet.num` number, for numeric and boolean facets. */
    val num: Double?,
    val count: Int,
    /**
     * Name of the entry whose id is [value], for facets that hold entry ids (e.g. spell `subclasses`,
     * background `feats`); `null` otherwise.
     */
    val entryName: String? = null,
    /** Source of the entry named by [entryName]. */
    val entrySource: String? = null,
)
