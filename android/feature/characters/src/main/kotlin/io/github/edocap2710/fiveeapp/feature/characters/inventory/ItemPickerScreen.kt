package io.github.edocap2710.fiveeapp.feature.characters.inventory

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.ui.books.BookChange
import io.github.edocap2710.fiveeapp.core.ui.component.EntryListRow
import io.github.edocap2710.fiveeapp.core.ui.component.RowPosition
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.component.UndoSnackbarEffect
import io.github.edocap2710.fiveeapp.core.ui.filter.FilterActions
import io.github.edocap2710.fiveeapp.core.ui.filter.FilterBar
import io.github.edocap2710.fiveeapp.core.ui.filter.FilterSheet
import io.github.edocap2710.fiveeapp.core.ui.pluralLabel
import io.github.edocap2710.fiveeapp.core.ui.sourcesLabel
import io.github.edocap2710.fiveeapp.core.ui.subtitleLabel
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.CharacterBooksFilter
import io.github.edocap2710.fiveeapp.feature.characters.R
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf
import io.github.edocap2710.fiveeapp.core.ui.R as CoreUiR

/** Stateful entry point: binds [ItemPickerScreen] to its [ItemPickerViewModel]. */
@Composable
internal fun ItemPickerRoute(
    characterId: Long,
    onOpenEntry: (EntryId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ItemPickerViewModel = koinViewModel(key = "items-$characterId") { parametersOf(characterId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    ItemPickerScreen(
        state = state,
        actions =
            ItemPickerActions(
                onQuery = viewModel::onQuery,
                onBooks = viewModel::onBooks,
                onAmount = viewModel::onAmount,
                onAdd = viewModel::onAdd,
                onAddByHand = viewModel::onAddByHand,
                onUndo = viewModel::onUndo,
                onAddSeen = viewModel::onAddSeen,
                onLoadMore = viewModel::onLoadMore,
                onOpenEntry = onOpenEntry,
                onBack = onBack,
                filter =
                    FilterActions(
                        onToggle = viewModel::onToggleValue,
                        onRange = viewModel::onRange,
                        onClearFacet = viewModel::onClearFacet,
                        onClearAll = viewModel::onClearAll,
                    ),
            ),
        modifier = modifier,
    )
}

internal data class ItemPickerActions(
    val onQuery: (String) -> Unit = {},
    val onBooks: (BookChange) -> Unit = {},
    val onAmount: (Int) -> Unit = {},
    val onAdd: (EntrySummary) -> Unit = {},
    val onAddByHand: (ItemText) -> Unit = {},
    val onUndo: () -> Unit = {},
    val onAddSeen: () -> Unit = {},
    val onLoadMore: () -> Unit = {},
    val onOpenEntry: (EntryId) -> Unit = {},
    val onBack: () -> Unit = {},
    val filter: FilterActions = FilterActions(),
)

/**
 * The items of the compendium under a search field and the filters of the item category. A tap adds the chosen
 * amount to the character and stays here, so several can be added in a row; what is not there can be written by
 * hand.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ItemPickerScreen(
    state: ItemPickerUiState,
    actions: ItemPickerActions,
    modifier: Modifier = Modifier,
) {
    // null: closed; ALL_FACETS: the full sheet; otherwise the key of the one facet shown.
    var sheet by rememberSaveable { mutableStateOf<String?>(null) }
    var writing by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    // The key makes a second one of the same item a new message.
    key(state.added?.count) {
        UndoSnackbarEffect(
            hostState = snackbar,
            message =
                state.added?.let {
                    stringResource(
                        R.string.inventory_added,
                        quantityLabel(it.quantity, it.name),
                    )
                },
            onUndo = actions.onUndo,
            onDismissed = actions.onAddSeen,
        )
    }
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.inventory_add)) },
                navigationIcon = {
                    IconButton(onClick = actions.onBack) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.characters_back),
                        )
                    }
                },
                windowInsets = WindowInsets(0.dp),
            )
        },
        snackbarHost = { SnackbarHost(snackbar, Modifier.navigationBarsPadding()) },
        contentWindowInsets = WindowInsets(0.dp),
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            NameField(state.query, actions.onQuery, Modifier.padding(horizontal = 16.dp).fillMaxWidth())
            FilterBar(
                kind = Kind.Item,
                filter = state.filter,
                quickFacets = state.quickFacets,
                actions = actions.filter,
                onOpenSheet = { sheet = ALL_FACETS },
                onOpenFacet = { sheet = it },
                modifier = Modifier.padding(vertical = 4.dp),
                books = { CharacterBooksFilter(state.shelf, actions.onBooks) },
            )
            Row(
                Modifier.padding(start = 16.dp, end = 4.dp).fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    state.matchCount
                        ?.let {
                            pluralStringResource(
                                CoreUiR.plurals.filter_match_count,
                                it,
                                it,
                            )
                        }.orEmpty(),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { writing = true }) { Text(stringResource(R.string.inventory_by_hand)) }
            }
            AmountRow(state.amount, actions.onAmount, Modifier.padding(horizontal = 16.dp))
            Items(state, actions, onWrite = { writing = true })
        }
    }
    sheet?.let { shown ->
        val single = shown != ALL_FACETS
        FilterSheet(
            kind = Kind.Item,
            filter = state.filter,
            facets = if (single) state.facets.filter { it.spec.key == shown } else state.facets,
            matchCount = state.matchCount,
            actions = actions.filter,
            onDismiss = { sheet = null },
            single = single,
        )
    }
    if (writing) {
        ItemDialog(
            title = stringResource(R.string.inventory_by_hand),
            // What was looked for and not found is most likely its name.
            initial = ItemText(name = if (state.items.isEmpty()) state.query.trim() else ""),
            byHand = true,
            onConfirm = {
                actions.onAddByHand(it)
                writing = false
            },
            onDismiss = { writing = false },
        )
    }
}

private const val ALL_FACETS = ""

/** "20 × Arrow", or just the name of a single item. */
@Composable
private fun quantityLabel(
    quantity: Int,
    name: String,
): String = if (quantity == 1) name else stringResource(R.string.characters_item_quantity, quantity, name)

/** How many a tap on an item adds. */
@Composable
private fun AmountRow(
    amount: Int,
    onAmount: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Text(stringResource(R.string.inventory_each_tap), style = MaterialTheme.typography.labelLarge)
        ItemPickerUiState.AMOUNTS.forEach { option ->
            FilterChip(
                selected = option == amount,
                onClick = { onAmount(option) },
                label = { Text(stringResource(R.string.inventory_amount, option)) },
            )
        }
    }
}

@Composable
private fun NameField(
    query: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val keyboard = LocalSoftwareKeyboardController.current
    TextField(
        value = query,
        onValueChange = onChange,
        placeholder = {
            Text(stringResource(R.string.inventory_search), maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onChange("") }) {
                    Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.inventory_clear_search))
                }
            }
        },
        singleLine = true,
        shape = CircleShape,
        colors =
            TextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
        modifier = modifier,
    )
}

@Composable
private fun Items(
    state: ItemPickerUiState,
    actions: ItemPickerActions,
    onWrite: () -> Unit,
) {
    if (state.items.isEmpty()) {
        if (state.isLoading) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else {
            ScreenPlaceholder(
                title = Kind.Item.pluralLabel(),
                message = stringResource(CoreUiR.string.filter_no_match),
                action = { Button(onClick = onWrite) { Text(stringResource(R.string.inventory_by_hand)) } },
            )
        }
        return
    }
    val listState = rememberLazyListState()
    val keyboard = LocalSoftwareKeyboardController.current
    val onAdd = { item: EntrySummary ->
        // It would cover the message that the item was added.
        keyboard?.hide()
        actions.onAdd(item)
    }
    // Another search or filter starts from the top.
    LaunchedEffect(state.query, state.filter) { listState.scrollToItem(0) }
    LoadMoreEffect(listState, actions.onLoadMore)
    LazyColumn(Modifier.fillMaxSize(), listState, contentPadding = PaddingValues(top = 4.dp, bottom = 72.dp)) {
        itemsIndexed(state.items, key = { _, item -> item.id.value }) { index, item ->
            val label = stringResource(R.string.inventory_add_named, quantityLabel(state.amount, item.name))
            val carried = state.carried[item.id] ?: 0
            EntryListRow(
                title = item.name,
                onClick = { onAdd(item) },
                position = RowPosition.of(index, state.items.size, more = !state.endReached),
                modifier =
                    Modifier.semantics {
                        onClick(label) {
                            onAdd(item)
                            true
                        }
                    },
                subtitle = item.subtitleLabel(),
                source = sourcesLabel(item.sources),
                supporting =
                    if (carried == 0) null else ({ Text(stringResource(R.string.inventory_have, carried)) }),
                trailing = {
                    IconButton(onClick = { actions.onOpenEntry(item.id) }) {
                        Icon(
                            Icons.Filled.Info,
                            contentDescription = stringResource(R.string.builder_open_entry, item.name),
                        )
                    }
                },
            )
        }
    }
}

/** Asks for the next page when the last visible row is near the end. */
@Composable
private fun LoadMoreEffect(
    listState: LazyListState,
    onLoadMore: () -> Unit,
) {
    val current by rememberUpdatedState(onLoadMore)
    LaunchedEffect(listState) {
        snapshotFlow {
            val info = listState.layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 1 - LOAD_AHEAD
        }.distinctUntilChanged().filter { it }.collect { current() }
    }
}

private const val LOAD_AHEAD = 10

@PreviewLightDark
@Composable
private fun ItemPickerPreview() {
    FiveeTheme(dynamicColor = false) {
        val shield = EntrySummary(EntryId("item:shield|xphb"), Kind.Item, "Shield", "XPHB", "Armor (Shield)")
        ItemPickerScreen(
            ItemPickerUiState(
                query = "shield",
                items = listOf(shield, shield.copy(id = EntryId("item:+1 shield|xdmg"), name = "+1 Shield")),
                carried = mapOf(shield.id to 1),
                isLoading = false,
                endReached = true,
                matchCount = 2,
            ),
            ItemPickerActions(),
        )
    }
}
