package io.github.edocap2710.fiveeapp.core.ui.filter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.NumRange
import io.github.edocap2710.fiveeapp.core.ui.R
import io.github.edocap2710.fiveeapp.core.ui.books.BooksFilter

/** Events of the filter chips and sheet. */
data class FilterActions(
    /** A value of a facet was selected or unselected (`"true"` for a flag). */
    val onToggle: (key: String, value: String) -> Unit = { _, _ -> },
    /** The range of a facet changed; `null` removes it. */
    val onRange: (key: String, range: NumRange?) -> Unit = { _, _ -> },
    val onClearFacet: (key: String) -> Unit = {},
    val onClearAll: () -> Unit = {},
)

/**
 * The row above a kind list: the [books] in use (those of the app, unless given), the "Filters" chip with the
 * number of active facets, the order of the list if it can be changed ([sorting]), a clear-all chip when anything
 * is active, and quick chips for the kind's most used facets. A flag chip toggles;
 * any other quick chip opens the filter sheet for its facet only.
 */
@Composable
fun FilterBar(
    kind: Kind,
    filter: EntryFilter,
    quickFacets: List<FacetState>,
    actions: FilterActions,
    onOpenSheet: () -> Unit,
    onOpenFacet: (key: String) -> Unit,
    modifier: Modifier = Modifier,
    books: @Composable () -> Unit = { BooksFilter() },
    sorting: (@Composable () -> Unit)? = null,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "books") { books() }
        item(key = "filters") { FiltersChip(activeCount = filter.activeKeys.size, onClick = onOpenSheet) }
        if (sorting != null) item(key = "sorting") { sorting() }
        if (!filter.isEmpty) {
            item(key = "clear") {
                AssistChip(
                    onClick = actions.onClearAll,
                    label = { Text(stringResource(R.string.filter_clear_all)) },
                    leadingIcon = { Icon(Icons.Filled.Clear, contentDescription = null) },
                )
            }
        }
        items(quickFacets, key = { it.spec.key }) { facet ->
            when (facet.spec.type) {
                FacetType.Flag -> FlagChip(facet = facet, filter = filter, onToggle = actions.onToggle)
                else -> FacetChip(kind = kind, facet = facet, filter = filter, onOpen = { onOpenFacet(facet.spec.key) })
            }
        }
    }
}

@Composable
private fun FiltersChip(
    activeCount: Int,
    onClick: () -> Unit,
) {
    val description =
        if (activeCount > 0) pluralStringResource(R.plurals.filter_active_filters, activeCount, activeCount) else null
    FilterChip(
        selected = activeCount > 0,
        onClick = onClick,
        label = { Text(stringResource(R.string.filter_filters)) },
        leadingIcon = {
            BadgedBox(
                badge = {
                    if (activeCount > 0) {
                        Badge(modifier = Modifier.semantics { contentDescription = description.orEmpty() }) {
                            Text(activeCount.toString())
                        }
                    }
                },
            ) {
                Icon(painterResource(R.drawable.ic_filter_list), contentDescription = null)
            }
        },
    )
}

@Composable
private fun FlagChip(
    facet: FacetState,
    filter: EntryFilter,
    onToggle: (String, String) -> Unit,
) {
    FilterChip(
        selected = FLAG_TRUE in filter.values[facet.spec.key].orEmpty(),
        onClick = { onToggle(facet.spec.key, FLAG_TRUE) },
        label = { Text(facetTitle(facet.spec.key)) },
    )
}

/** A values or range facet: shows the current selection; tapping opens the sheet for that facet only. */
@Composable
private fun FacetChip(
    kind: Kind,
    facet: FacetState,
    filter: EntryFilter,
    onOpen: () -> Unit,
) {
    val key = facet.spec.key
    val title = facetTitle(key)
    val range = filter.ranges[key]
    val selected = filter.values[key].orEmpty()
    val first = facet.options.firstOrNull { it.value in selected }
    val label =
        when {
            range != null -> {
                stringResource(
                    R.string.filter_chip_selection,
                    title,
                    rangeLabel(kind, key, range, facet.options.rangeStops()),
                )
            }

            first == null -> {
                title
            }

            selected.size == 1 -> {
                stringResource(R.string.filter_chip_selection, title, facetValueLabel(kind, key, first))
            }

            else -> {
                stringResource(
                    R.string.filter_chip_more,
                    stringResource(R.string.filter_chip_selection, title, facetValueLabel(kind, key, first)),
                    selected.size - 1,
                )
            }
        }
    FilterChip(
        selected = range != null || selected.isNotEmpty(),
        onClick = onOpen,
        label = { Text(label) },
        trailingIcon = { Icon(Icons.Filled.ArrowDropDown, contentDescription = null) },
    )
}
