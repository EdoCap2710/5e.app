package io.github.edocap2710.fiveeapp.feature.browse.filter

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.RangeSliderState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption
import io.github.edocap2710.fiveeapp.core.model.facets.NumRange
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.browse.FacetState
import io.github.edocap2710.fiveeapp.feature.browse.R
import kotlin.math.roundToInt

/**
 * Bottom sheet with the given [facets] of the kind: flags, multi-select values with counts, and
 * ranges. With every facet it is the full filter sheet; with one (a quick chip was tapped) it shows
 * only that facet, titled with its name, and its clear button clears only that facet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FilterSheet(
    kind: Kind,
    filter: EntryFilter,
    facets: List<FacetState>,
    matchCount: Int?,
    actions: FilterActions,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    single: Boolean = false,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded)),
    ) {
        FilterSheetContent(
            kind = kind,
            filter = filter,
            facets = facets,
            matchCount = matchCount,
            actions = actions,
            onDone = onDismiss,
            single = single,
        )
    }
}

@Composable
internal fun FilterSheetContent(
    kind: Kind,
    filter: EntryFilter,
    facets: List<FacetState>,
    matchCount: Int?,
    actions: FilterActions,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
    single: Boolean = false,
) {
    val shown = facets.filter { it.options.isNotEmpty() }
    // Quick facets lead, then the flags as one section, then everything else.
    val flags = shown.filter { it.spec.type == FacetType.Flag }
    val leading = shown.filter { it.spec.quick && it.spec.type != FacetType.Flag }
    val trailing = shown.filter { !it.spec.quick && it.spec.type != FacetType.Flag }
    val singleKey =
        facets
            .singleOrNull()
            ?.spec
            ?.key
            ?.takeIf { single }
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = if (singleKey != null) facetTitle(singleKey) else stringResource(R.string.browse_filters),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f).semantics { heading() },
            )
            if (singleKey != null) {
                TextButton(onClick = { actions.onClearFacet(singleKey) }, enabled = singleKey in filter.activeKeys) {
                    Text(stringResource(R.string.browse_clear_facet))
                }
            } else {
                TextButton(onClick = actions.onClearAll, enabled = !filter.isEmpty) {
                    Text(stringResource(R.string.browse_clear_all))
                }
            }
        }
        HorizontalDivider()
        LazyColumn(
            modifier = Modifier.weight(1f, fill = false),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            items(leading, key = { it.spec.key }) { facet ->
                FacetSection(
                    kind,
                    facet,
                    filter,
                    actions,
                    showTitle =
                        singleKey == null,
                )
            }
            if (flags.isNotEmpty()) {
                item(key = "flags") { FlagSection(flags = flags, filter = filter, onToggle = actions.onToggle) }
            }
            items(trailing, key = { it.spec.key }) { facet ->
                FacetSection(
                    kind,
                    facet,
                    filter,
                    actions,
                    showTitle =
                        singleKey == null,
                )
            }
        }
        HorizontalDivider()
        Button(onClick = onDone, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Text(
                if (matchCount == null) {
                    stringResource(R.string.browse_close_filters)
                } else {
                    pluralStringResource(R.plurals.browse_show_results, matchCount, matchCount)
                },
            )
        }
    }
}

@Composable
private fun FacetSection(
    kind: Kind,
    facet: FacetState,
    filter: EntryFilter,
    actions: FilterActions,
    showTitle: Boolean,
) {
    Column {
        if (showTitle) SectionTitle(facetTitle(facet.spec.key))
        when (facet.spec.type) {
            FacetType.Range -> {
                FacetRangeSlider(
                    kind = kind,
                    key = facet.spec.key,
                    range = filter.ranges[facet.spec.key],
                    stops = facet.options.rangeStops(),
                    onRange = { actions.onRange(facet.spec.key, it) },
                )
            }

            else -> {
                ValueChips(kind = kind, facet = facet, filter = filter, onToggle = actions.onToggle)
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(bottom = 8.dp).semantics { heading() },
    )
}

@Composable
private fun FlagSection(
    flags: List<FacetState>,
    filter: EntryFilter,
    onToggle: (String, String) -> Unit,
) {
    Column {
        SectionTitle(stringResource(R.string.browse_filter_properties))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            flags.forEach { facet ->
                val count = facet.options.firstOrNull()?.count ?: 0
                FilterChip(
                    selected = FLAG_TRUE in filter.values[facet.spec.key].orEmpty(),
                    onClick = { onToggle(facet.spec.key, FLAG_TRUE) },
                    label = { Text(stringResource(R.string.browse_option_count, facetTitle(facet.spec.key), count)) },
                )
            }
        }
    }
}

@Composable
private fun ValueChips(
    kind: Kind,
    facet: FacetState,
    filter: EntryFilter,
    onToggle: (String, String) -> Unit,
) {
    val key = facet.spec.key
    val selected = filter.values[key].orEmpty()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        facet.options.forEach { option ->
            FilterChip(
                selected = option.value in selected,
                onClick = { onToggle(key, option.value) },
                label = {
                    Text(stringResource(R.string.browse_option_count, facetValueLabel(kind, key, option), option.count))
                },
            )
        }
    }
}

/**
 * A range slider over the distinct values [stops] of a numeric facet. It moves freely while dragged
 * and reports the range once the drag ends; ends on the first or last stop are open.
 */
@Composable
internal fun FacetRangeSlider(
    kind: Kind,
    key: String,
    range: NumRange?,
    stops: List<Double>,
    onRange: (NumRange?) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (stops.size < 2) return
    val slider =
        remember(range, stops) {
            val committed = rangePositions(range, stops)
            RangeSliderState(
                committed.first.toFloat(),
                committed.last.toFloat(),
                (stops.size - 2).coerceAtLeast(0),
                0f..stops.lastIndex.toFloat(),
            )
        }
    val positions = slider.startValue..slider.endValue
    Column(modifier = modifier) {
        Text(
            text = rangeLabel(kind, key, rangeOf(positions.toStops(), stops) ?: NumRange(), stops),
            style = MaterialTheme.typography.bodyMedium,
        )
        RangeSlider(
            state = slider,
            // The thumbs sit near the screen edges: keep the back gesture from stealing their drags.
            modifier = Modifier.systemGestureExclusion(),
            onValueChange = { moved ->
                slider.startValue = moved.start
                slider.endValue = moved.endInclusive
            },
            onValueChangeFinished = {
                onRange(rangeOf((slider.startValue..slider.endValue).toStops(), stops))
            },
        )
    }
}

private fun ClosedFloatingPointRange<Float>.toStops(): IntRange = start.roundToInt()..endInclusive.roundToInt()

private val previewFacets =
    listOf(
        FacetState(
            FacetSpec("level", FacetType.Range, quick = true),
            (0..9).map { FacetOption(it.toString(), it.toDouble(), 10) },
        ),
        FacetState(
            FacetSpec("school", FacetType.Values, quick = true),
            listOf(FacetOption("evocation", null, 136), FacetOption("illusion", null, 38)),
        ),
        FacetState(FacetSpec("ritual", FacetType.Flag, quick = true), listOf(FacetOption("true", 1.0, 37))),
    )

@PreviewLightDark
@Composable
private fun FilterSheetContentPreview() {
    FiveeTheme(dynamicColor = false) {
        Surface {
            FilterSheetContent(
                kind = Kind.Spell,
                filter =
                    EntryFilter(
                        values = mapOf("school" to setOf("evocation")),
                        ranges =
                            mapOf("level" to NumRange(3.0, 3.0)),
                    ),
                facets = previewFacets,
                matchCount = 12,
                actions = FilterActions(),
                onDone = {},
            )
        }
    }
}
