package io.github.edocap2710.fiveeapp.feature.browse

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.pluralLabel
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Stateful entry point: binds [KindListScreen] to the [KindListViewModel] of [kind]. */
@Composable
internal fun KindListRoute(
    kind: Kind,
    onOpenEntry: (EntryId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    selectedEntry: EntryId? = null,
    viewModel: KindListViewModel = koinViewModel(parameters = { parametersOf(kind) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    KindListScreen(
        state = state,
        onOpenEntry = onOpenEntry,
        onLoadMore = viewModel::onLoadMore,
        onBack = onBack,
        modifier = modifier,
        selectedEntry = selectedEntry,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun KindListScreen(
    state: KindListUiState,
    onOpenEntry: (EntryId) -> Unit,
    onLoadMore: () -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    selectedEntry: EntryId? = null,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(state.kind.pluralLabel()) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.browse_back))
                }
            },
            // The app shell already pads the content for the status bar.
            windowInsets = WindowInsets(0.dp),
        )
        when {
            state.entries.isEmpty() && state.isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            state.entries.isEmpty() -> {
                ScreenPlaceholder(
                    title = state.kind.pluralLabel(),
                    message = stringResource(R.string.browse_kind_empty),
                )
            }

            else -> {
                KindEntryList(
                    state = state,
                    selectedEntry = selectedEntry,
                    onOpenEntry = onOpenEntry,
                    onLoadMore = onLoadMore,
                )
            }
        }
    }
}

@Composable
private fun KindEntryList(
    state: KindListUiState,
    selectedEntry: EntryId?,
    onOpenEntry: (EntryId) -> Unit,
    onLoadMore: () -> Unit,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    LoadMoreEffect(listState = listState, onLoadMore = onLoadMore)
    LazyColumn(modifier = modifier.fillMaxSize(), state = listState) {
        items(state.entries, key = { it.id.value }) { entry ->
            ListItem(
                onClick = { onOpenEntry(entry.id) },
                selected = entry.id == selectedEntry,
                supportingContent = entry.subtitle?.let { { Text(it) } },
                trailingContent = { Text(entry.source, style = MaterialTheme.typography.labelMedium) },
            ) {
                Text(entry.name)
            }
        }
        if (!state.endReached) {
            item(key = "loading") {
                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
        }
    }
}

/** Asks for the next page when the last visible row is within [threshold] rows of the end. */
@Composable
private fun LoadMoreEffect(
    listState: LazyListState,
    onLoadMore: () -> Unit,
    threshold: Int = 10,
) {
    val currentOnLoadMore by rememberUpdatedState(onLoadMore)
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 1 - threshold
        }.distinctUntilChanged()
            .filter { it }
            .collect { currentOnLoadMore() }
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
                    endReached = true,
                ),
            onOpenEntry = {},
            onLoadMore = {},
            onBack = {},
        )
    }
}
