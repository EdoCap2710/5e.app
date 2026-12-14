package io.github.edocap2710.fiveeapp.feature.favorites

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.data.library.CollectionSummary
import io.github.edocap2710.fiveeapp.core.data.library.FavoriteItem
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.ui.component.EntryListRow
import io.github.edocap2710.fiveeapp.core.ui.component.RowPosition
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.component.SearchAction
import io.github.edocap2710.fiveeapp.core.ui.component.TextInputDialog
import io.github.edocap2710.fiveeapp.core.ui.component.UndoSnackbarEffect
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.koin.compose.viewmodel.koinViewModel

/** Stateful entry point: binds [FavoritesScreen] to its [FavoritesViewModel]. */
@Composable
internal fun FavoritesRoute(
    onOpenCollection: (Long) -> Unit,
    onOpenEntry: (EntryId) -> Unit,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
    selectedEntry: EntryId? = null,
    viewModel: FavoritesViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    FavoritesScreen(
        state = state,
        onSelectTab = viewModel::onSelectTab,
        onOpenEntry = onOpenEntry,
        onRemoveFavorite = viewModel::onRemoveFavorite,
        onUndoRemoveFavorite = viewModel::onUndoRemoveFavorite,
        onUndoDismissed = viewModel::onUndoDismissed,
        onOpenCollection = onOpenCollection,
        onNewCollection = viewModel::onNewCollection,
        onRenameCollection = viewModel::onRenameCollection,
        onDeleteCollection = viewModel::onDeleteCollection,
        onConfirmDialog = viewModel::onConfirmDialog,
        onDismissDialog = viewModel::onDismissDialog,
        modifier = modifier,
        onSearch = onSearch,
        selectedEntry = selectedEntry,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FavoritesScreen(
    state: FavoritesUiState,
    onSelectTab: (FavoritesTab) -> Unit,
    onOpenEntry: (EntryId) -> Unit,
    onRemoveFavorite: (EntryId) -> Unit,
    onOpenCollection: (Long) -> Unit,
    onNewCollection: () -> Unit,
    onRenameCollection: (CollectionSummary) -> Unit,
    onDeleteCollection: (CollectionSummary) -> Unit,
    onConfirmDialog: (String) -> Unit,
    onDismissDialog: () -> Unit,
    modifier: Modifier = Modifier,
    onUndoRemoveFavorite: () -> Unit = {},
    onUndoDismissed: () -> Unit = {},
    onSearch: () -> Unit = {},
    selectedEntry: EntryId? = null,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val removed = state.removedFavorite
    UndoSnackbarEffect(
        hostState = snackbarHostState,
        message = removed?.let { stringResource(R.string.favorites_removed, it.entry?.name ?: it.entryId.value) },
        onUndo = onUndoRemoveFavorite,
        onDismissed = onUndoDismissed,
    )
    Scaffold(
        modifier = modifier,
        topBar = {
            Column {
                TopAppBar(
                    title = { Text(stringResource(R.string.favorites_title)) },
                    actions = { SearchAction(onClick = onSearch) },
                    // The app shell already pads the content for the status bar.
                    windowInsets = WindowInsets(0.dp),
                )
                FavoritesTabs(selected = state.tab, onSelectTab = onSelectTab)
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState, Modifier.navigationBarsPadding()) },
        floatingActionButton = {
            // Only with collections to add to: the empty state has its own button.
            if (state.tab == FavoritesTab.Collections && state.collections.isNotEmpty()) {
                FloatingActionButton(onClick = onNewCollection, modifier = Modifier.navigationBarsPadding()) {
                    Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.favorites_new_collection))
                }
            }
        },
        // The app shell pads for the system bars; the floating button and the snackbar pad for the gesture bar.
        contentWindowInsets = WindowInsets(0.dp),
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (state.tab) {
                FavoritesTab.Favorites -> {
                    FavoritesList(
                        favorites = state.favorites,
                        selectedEntry = selectedEntry,
                        onOpenEntry = onOpenEntry,
                        onRemoveFavorite = onRemoveFavorite,
                    )
                }

                FavoritesTab.Collections -> {
                    CollectionsList(
                        collections = state.collections,
                        onOpenCollection = onOpenCollection,
                        onNewCollection = onNewCollection,
                        onRenameCollection = onRenameCollection,
                        onDeleteCollection = onDeleteCollection,
                    )
                }
            }
        }
    }
    FavoritesDialogs(dialog = state.dialog, onConfirm = onConfirmDialog, onDismiss = onDismissDialog)
}

@Composable
private fun FavoritesTabs(
    selected: FavoritesTab,
    onSelectTab: (FavoritesTab) -> Unit,
) {
    // A Tab draws both states in one colour unless told otherwise: the open tab takes the accent.
    val active = MaterialTheme.colorScheme.primary
    val inactive = MaterialTheme.colorScheme.onSurfaceVariant
    PrimaryTabRow(selectedTabIndex = selected.ordinal) {
        Tab(
            selected = selected == FavoritesTab.Favorites,
            onClick = { onSelectTab(FavoritesTab.Favorites) },
            text = { Text(stringResource(R.string.favorites_tab_favorites)) },
            selectedContentColor = active,
            unselectedContentColor = inactive,
        )
        Tab(
            selected = selected == FavoritesTab.Collections,
            onClick = { onSelectTab(FavoritesTab.Collections) },
            text = { Text(stringResource(R.string.favorites_tab_collections)) },
            selectedContentColor = active,
            unselectedContentColor = inactive,
        )
    }
}

@Composable
private fun FavoritesDialogs(
    dialog: FavoritesDialog,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        FavoritesDialog.None -> {}

        FavoritesDialog.Create -> {
            TextInputDialog(
                title = stringResource(R.string.favorites_new_collection),
                label = stringResource(R.string.favorites_collection_name),
                confirmLabel = stringResource(R.string.favorites_create),
                dismissLabel = stringResource(R.string.favorites_cancel),
                onConfirm = onConfirm,
                onDismiss = onDismiss,
            )
        }

        is FavoritesDialog.Rename -> {
            TextInputDialog(
                title = stringResource(R.string.favorites_rename_collection),
                label = stringResource(R.string.favorites_collection_name),
                confirmLabel = stringResource(R.string.favorites_save),
                dismissLabel = stringResource(R.string.favorites_cancel),
                onConfirm = onConfirm,
                onDismiss = onDismiss,
                initialText = dialog.currentName,
            )
        }

        is FavoritesDialog.ConfirmDelete -> {
            ConfirmDeleteDialog(name = dialog.name, onConfirm = { onConfirm("") }, onDismiss = onDismiss)
        }
    }
}

@Composable
private fun FavoritesList(
    favorites: List<FavoriteItem>,
    selectedEntry: EntryId?,
    onOpenEntry: (EntryId) -> Unit,
    onRemoveFavorite: (EntryId) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (favorites.isEmpty()) {
        ScreenPlaceholder(
            title = stringResource(R.string.favorites_empty_title),
            message = stringResource(R.string.favorites_empty),
            modifier = modifier,
            icon = rememberVectorPainter(Icons.Filled.Star),
        )
        return
    }
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)) {
        itemsIndexed(favorites, key = { _, favorite -> favorite.entryId.value }) { index, favorite ->
            EntryRow(
                entryId = favorite.entryId,
                entry = favorite.entry,
                onOpen = { onOpenEntry(favorite.entryId) },
                position = RowPosition.of(index, favorites.size),
                selected = favorite.entryId == selectedEntry,
                trailing = {
                    IconButton(
                        onClick = { onRemoveFavorite(favorite.entryId) },
                        modifier = Modifier.align(Alignment.CenterVertically),
                    ) {
                        Icon(
                            Icons.Filled.Star,
                            contentDescription = stringResource(R.string.favorites_remove),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                },
            )
        }
    }
}

@Composable
private fun CollectionsList(
    collections: List<CollectionSummary>,
    onOpenCollection: (Long) -> Unit,
    onNewCollection: () -> Unit,
    onRenameCollection: (CollectionSummary) -> Unit,
    onDeleteCollection: (CollectionSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (collections.isEmpty()) {
        ScreenPlaceholder(
            title = stringResource(R.string.favorites_collections_empty_title),
            message = stringResource(R.string.favorites_collections_empty),
            modifier = modifier,
            icon = rememberVectorPainter(Icons.AutoMirrored.Filled.List),
            action = {
                Button(onClick = onNewCollection) {
                    Icon(
                        Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(ButtonDefaults.IconSize),
                    )
                    Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                    Text(stringResource(R.string.favorites_new_collection))
                }
            },
        )
        return
    }
    // Leaves room for the floating button under the last row.
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 88.dp)) {
        itemsIndexed(collections, key = { _, collection -> collection.id }) { index, collection ->
            EntryListRow(
                title = collection.name,
                onClick = { onOpenCollection(collection.id) },
                position = RowPosition.of(index, collections.size),
                subtitle =
                    pluralStringResource(
                        R.plurals.favorites_collection_entries,
                        collection.itemCount,
                        collection.itemCount,
                    ),
                trailing = {
                    CollectionMenu(
                        onRename = { onRenameCollection(collection) },
                        onDelete = { onDeleteCollection(collection) },
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                },
            )
        }
    }
}

@Composable
private fun CollectionMenu(
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.favorites_more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.favorites_rename)) },
                onClick = {
                    expanded = false
                    onRename()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.favorites_delete_collection)) },
                onClick = {
                    expanded = false
                    onDelete()
                },
            )
        }
    }
}

private val previewFavorites =
    listOf(
        FavoriteItem(
            EntryId("spell:fireball|xphb"),
            EntrySummary(EntryId("spell:fireball|xphb"), Kind.Spell, "Fireball", "XPHB", "Level 3 Evocation"),
            addedAt = 2,
        ),
        FavoriteItem(EntryId("spell:removed|xphb"), entry = null, addedAt = 1),
    )

private val previewCollections =
    listOf(CollectionSummary(1, "My warlock", itemCount = 2, createdAt = 1, updatedAt = 2))

@PreviewLightDark
@Composable
private fun FavoritesScreenPreview() {
    FiveeTheme(dynamicColor = false) {
        FavoritesScreen(
            state = FavoritesUiState(favorites = previewFavorites),
            onSelectTab = {},
            onOpenEntry = {},
            onRemoveFavorite = {},
            onOpenCollection = {},
            onNewCollection = {},
            onRenameCollection = {},
            onDeleteCollection = {},
            onConfirmDialog = {},
            onDismissDialog = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun CollectionsTabPreview() {
    FiveeTheme(dynamicColor = false) {
        FavoritesScreen(
            state = FavoritesUiState(tab = FavoritesTab.Collections, collections = previewCollections),
            onSelectTab = {},
            onOpenEntry = {},
            onRemoveFavorite = {},
            onOpenCollection = {},
            onNewCollection = {},
            onRenameCollection = {},
            onDeleteCollection = {},
            onConfirmDialog = {},
            onDismissDialog = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun FavoritesScreenEmptyPreview() {
    FiveeTheme(dynamicColor = false) {
        FavoritesScreen(
            state = FavoritesUiState(),
            onSelectTab = {},
            onOpenEntry = {},
            onRemoveFavorite = {},
            onOpenCollection = {},
            onNewCollection = {},
            onRenameCollection = {},
            onDeleteCollection = {},
            onConfirmDialog = {},
            onDismissDialog = {},
        )
    }
}
