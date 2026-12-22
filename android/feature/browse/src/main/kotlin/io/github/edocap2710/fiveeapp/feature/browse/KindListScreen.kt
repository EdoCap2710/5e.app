package io.github.edocap2710.fiveeapp.feature.browse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntrySort
import io.github.edocap2710.fiveeapp.core.ui.books.BooksFilter
import io.github.edocap2710.fiveeapp.core.ui.component.EntryListRow
import io.github.edocap2710.fiveeapp.core.ui.component.FastScroller
import io.github.edocap2710.fiveeapp.core.ui.component.RowPosition
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.component.SearchAction
import io.github.edocap2710.fiveeapp.core.ui.filter.FilterActions
import io.github.edocap2710.fiveeapp.core.ui.filter.FilterBar
import io.github.edocap2710.fiveeapp.core.ui.filter.FilterSheet
import io.github.edocap2710.fiveeapp.core.ui.filter.SortChip
import io.github.edocap2710.fiveeapp.core.ui.placeLabel
import io.github.edocap2710.fiveeapp.core.ui.pluralLabel
import io.github.edocap2710.fiveeapp.core.ui.sourcesLabel
import io.github.edocap2710.fiveeapp.core.ui.subtitleLabel
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import io.github.edocap2710.fiveeapp.core.ui.R as CoreUiR

/** Stateful entry point: binds [KindListScreen] to the [KindListViewModel] of [kind]. */
@Composable
internal fun KindListRoute(
    kind: Kind,
    onOpenEntry: (EntryId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
    selectedEntry: EntryId? = null,
    viewModel: KindListViewModel = koinViewModel(parameters = { parametersOf(kind) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    KindListScreen(
        state = state,
        onOpenEntry = onOpenEntry,
        onBack = onBack,
        onSearch = onSearch,
        onSort = viewModel::onSort,
        filterActions =
            FilterActions(
                onToggle = viewModel::onToggleValue,
                onRange = viewModel::onRangeChange,
                onClearFacet = viewModel::onClearFacet,
                onClearAll = viewModel::onClearAll,
            ),
        modifier = modifier,
        selectedEntry = selectedEntry,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KindListScreen(
    state: KindListUiState,
    onOpenEntry: (EntryId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
    selectedEntry: EntryId? = null,
    filterActions: FilterActions = FilterActions(),
    onSort: (EntrySort) -> Unit = {},
) {
    // null: closed; ALL_FACETS: the full sheet; otherwise the key of the one facet shown.
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(state.kind.pluralLabel()) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.browse_back))
                }
            },
            actions = { SearchAction(onClick = onSearch) },
            // The app shell already pads the content for the status bar.
            windowInsets = WindowInsets(0.dp),
        )
        if (state.facets.isNotEmpty()) {
            FilterBar(
                kind = state.kind,
                filter = state.filter,
                quickFacets = state.quickFacets,
                actions = filterActions,
                onOpenSheet = { sheet = ALL_FACETS },
                onOpenFacet = { sheet = it },
                modifier = Modifier.padding(bottom = 4.dp),
                sorting =
                    if (EntrySort.of(state.kind).size > 1) {
                        { SortChip(state.kind, state.sort, onSort) }
                    } else {
                        null
                    },
            )
            val count = state.matchCount
            if (!state.filter.isEmpty && count != null) {
                Text(
                    text = pluralStringResource(CoreUiR.plurals.filter_match_count, count, count),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
        } else {
            BooksFilter(Modifier.padding(horizontal = 16.dp))
        }
        when {
            state.entries.isEmpty() && state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            state.entries.isEmpty() -> {
                ScreenPlaceholder(
                    title = state.kind.pluralLabel(),
                    message =
                        stringResource(
                            if (state.filter.isEmpty) R.string.browse_kind_empty else CoreUiR.string.filter_no_match,
                        ),
                )
            }

            else -> {
                KindEntryList(
                    state = state,
                    selectedEntry = selectedEntry,
                    onOpenEntry = onOpenEntry,
                )
            }
        }
    }
    sheet?.let { shown ->
        val single = shown != ALL_FACETS
        FilterSheet(
            kind = state.kind,
            filter = state.filter,
            facets = if (single) state.facets.filter { it.spec.key == shown } else state.facets,
            matchCount = state.matchCount,
            actions = filterActions,
            onDismiss = { sheet = null },
            single = single,
        )
    }
}

private const val ALL_FACETS = ""

@Composable
private fun KindEntryList(
    state: KindListUiState,
    selectedEntry: EntryId?,
    onOpenEntry: (EntryId) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Another filter or order starts from the top.
    val listState = rememberSaveable(state.filter, state.sort, saver = LazyListState.Saver) { LazyListState() }
    val count = state.entries.size
    Box(modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp),
        ) {
            itemsIndexed(state.entries, key = { _, entry -> entry.id.value }, contentType = { _, _ -> "entry" }) {
                index,
                entry,
                ->
                EntryListRow(
                    title = entry.name,
                    onClick = { onOpenEntry(entry.id) },
                    position = RowPosition.of(index, count),
                    subtitle = entry.subtitleLabel(),
                    source = sourcesLabel(entry.sources),
                    selected = entry.id == selectedEntry,
                )
            }
        }
        FastScroller(listState) { index ->
            state.entries
                .getOrNull(index)
                ?.placeLabel(state.sort.key)
                .orEmpty()
        }
    }
}

@PreviewLightDark
@Composable
private fun KindListScreenPreview() {
    FiveeTheme(dynamicColor = false) {
        KindListScreen(
            state =
                KindListUiState(
                    kind = Kind.Spell,
                    entries =
                        listOf(
                            EntrySummary(
                                EntryId("spell:fire bolt|xphb"),
                                Kind.Spell,
                                "Fire Bolt",
                                "XPHB",
                                "Evocation Cantrip",
                                facts = mapOf("castingTime" to listOf("action")),
                            ),
                            EntrySummary(
                                EntryId("spell:fireball|xphb"),
                                Kind.Spell,
                                "Fireball",
                                "XPHB",
                                "Level 3 Evocation",
                            ),
                        ),
                    isLoading = false,
                ),
            onOpenEntry = {},
            onBack = {},
        )
    }
}
