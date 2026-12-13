package io.github.edocap2710.fiveeapp.feature.favorites

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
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
    onSearch: () -> Unit = {},
    selectedEntry: EntryId? = null,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            TopAppBar(
                title = { Text(stringResource(R.string.favorites_title)) },
                actions = { SearchAction(onClick = onSearch) },
                // The app shell already pads the content for the status bar.
                windowInsets = WindowInsets(0.dp),
            )
            PrimaryTabRow(selectedTabIndex = state.tab.ordinal) {
                Tab(
                    selected = state.tab == FavoritesTab.Favorites,
                    onClick = { onSelectTab(FavoritesTab.Favorites) },
                    text = { Text(stringResource(R.string.favorites_tab_favorites)) },
                )
                Tab(
                    selected = state.tab == FavoritesTab.Collections,
                    onClick = { onSelectTab(FavoritesTab.Collections) },
                    text = { Text(stringResource(R.string.favorites_tab_collections)) },
                )
            }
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
                        onRenameCollection = onRenameCollection,
                        onDeleteCollection = onDeleteCollection,
                    )
                }
            }
        }
        if (state.tab == FavoritesTab.Collections) {
            FloatingActionButton(
                onClick = onNewCollection,
                modifier = Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(16.dp),
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.favorites_new_collection))
            }
        }
    }
    FavoritesDialogs(dialog = state.dialog, onConfirm = onConfirmDialog, onDismiss = onDismissDialog)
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
            title = stringResource(R.string.favorites_title),
            message = stringResource(R.string.favorites_empty),
            modifier = modifier,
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
    onRenameCollection: (CollectionSummary) -> Unit,
    onDeleteCollection: (CollectionSummary) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (collections.isEmpty()) {
        ScreenPlaceholder(
            title = stringResource(R.string.favorites_collections_empty_title),
            message = stringResource(R.string.favorites_collections_empty),
            modifier = modifier,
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
