package io.github.edocap2710.fiveeapp.feature.favorites

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.data.library.CollectionItem
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.ui.component.RowPosition
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.component.TextInputDialog
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** Stateful entry point: binds [CollectionScreen] to the [CollectionViewModel] of [collectionId]. */
@Composable
internal fun CollectionRoute(
    collectionId: Long,
    onOpenEntry: (EntryId) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    selectedEntry: EntryId? = null,
    viewModel: CollectionViewModel = koinViewModel(parameters = { parametersOf(collectionId) }),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val currentOnBack by rememberUpdatedState(onBack)
    LaunchedEffect(state.deleted) {
        if (state.deleted) currentOnBack()
    }
    CollectionScreen(
        state = state,
        actions =
            CollectionActions(
                onBack = onBack,
                onOpenEntry = onOpenEntry,
                onToggleEditing = viewModel::onToggleEditing,
                onMoveUp = viewModel::onMoveUp,
                onMoveDown = viewModel::onMoveDown,
                onRemoveItem = viewModel::onRemoveItem,
                onEditNote = viewModel::onEditNote,
                onRename = viewModel::onRename,
                onDelete = viewModel::onDelete,
                onConfirmDialog = viewModel::onConfirmDialog,
                onDismissDialog = viewModel::onDismissDialog,
            ),
        modifier = modifier,
        selectedEntry = selectedEntry,
    )
}

/** Everything the collection screen can ask for, grouped to keep the composable signatures short. */
internal data class CollectionActions(
    val onBack: () -> Unit = {},
    val onOpenEntry: (EntryId) -> Unit = {},
    val onToggleEditing: () -> Unit = {},
    val onMoveUp: (EntryId) -> Unit = {},
    val onMoveDown: (EntryId) -> Unit = {},
    val onRemoveItem: (EntryId) -> Unit = {},
    val onEditNote: (CollectionItem) -> Unit = {},
    val onRename: () -> Unit = {},
    val onDelete: () -> Unit = {},
    val onConfirmDialog: (String) -> Unit = {},
    val onDismissDialog: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CollectionScreen(
    state: CollectionUiState,
    actions: CollectionActions,
    modifier: Modifier = Modifier,
    selectedEntry: EntryId? = null,
) {
    val loaded = state.content as? CollectionContent.Loaded
    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(loaded?.name.orEmpty()) },
            navigationIcon = {
                IconButton(onClick = actions.onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.favorites_back),
                    )
                }
            },
            actions = {
                if (loaded != null) {
                    CollectionTopBarActions(
                        editing = state.editing,
                        canEdit = loaded.items.isNotEmpty(),
                        actions = actions,
                    )
                }
            },
            // The app shell already pads the content for the status bar.
            windowInsets = WindowInsets(0.dp),
        )
        when (val content = state.content) {
            CollectionContent.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            CollectionContent.NotFound -> {
                ScreenPlaceholder(
                    title = stringResource(R.string.collection_not_found_title),
                    message = stringResource(R.string.collection_not_found_message),
                )
            }

            is CollectionContent.Loaded -> {
                if (content.items.isEmpty()) {
                    ScreenPlaceholder(
                        title = stringResource(R.string.collection_empty_title),
                        message = stringResource(R.string.collection_empty_message),
                    )
                } else {
                    CollectionItems(
                        items = content.items,
                        editing = state.editing,
                        selectedEntry = selectedEntry,
                        actions = actions,
                    )
                }
            }
        }
    }
    CollectionDialogs(dialog = state.dialog, onConfirm = actions.onConfirmDialog, onDismiss = actions.onDismissDialog)
}

@Composable
private fun CollectionTopBarActions(
    editing: Boolean,
    canEdit: Boolean,
    actions: CollectionActions,
) {
    if (canEdit) {
        IconButton(onClick = actions.onToggleEditing) {
            if (editing) {
                Icon(Icons.Filled.Check, contentDescription = stringResource(R.string.collection_done))
            } else {
                Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.collection_edit))
            }
        }
    }
    var menuExpanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { menuExpanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.favorites_more_options))
        }
        DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.favorites_rename)) },
                onClick = {
                    menuExpanded = false
                    actions.onRename()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.favorites_delete_collection)) },
                onClick = {
                    menuExpanded = false
                    actions.onDelete()
                },
            )
        }
    }
}

@Composable
private fun CollectionItems(
    items: List<CollectionItem>,
    editing: Boolean,
    selectedEntry: EntryId?,
    actions: CollectionActions,
    modifier: Modifier = Modifier,
) {
    LazyColumn(modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = 16.dp)) {
        itemsIndexed(items, key = { _, item -> item.entryId.value }) { index, item ->
            EntryRow(
                entryId = item.entryId,
                entry = item.entry,
                onOpen = { if (editing) actions.onEditNote(item) else actions.onOpenEntry(item.entryId) },
                position = RowPosition.of(index, items.size),
                selected = !editing && item.entryId == selectedEntry,
                note = item.note,
                trailing =
                    if (editing) {
                        {
                            ItemControls(
                                name = item.entry?.name ?: item.entryId.value,
                                isFirst = index == 0,
                                isLast = index == items.lastIndex,
                                onMoveUp = { actions.onMoveUp(item.entryId) },
                                onMoveDown = { actions.onMoveDown(item.entryId) },
                                onRemove = { actions.onRemoveItem(item.entryId) },
                                modifier = Modifier.align(Alignment.CenterVertically),
                            )
                        }
                    } else {
                        null
                    },
            )
        }
    }
}

@Composable
private fun ItemControls(
    name: String,
    isFirst: Boolean,
    isLast: Boolean,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onMoveUp, enabled = !isFirst) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.collection_move_up, name))
        }
        IconButton(onClick = onMoveDown, enabled = !isLast) {
            Icon(
                Icons.Filled.KeyboardArrowDown,
                contentDescription = stringResource(R.string.collection_move_down, name),
            )
        }
        IconButton(onClick = onRemove) {
            Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.collection_remove, name))
        }
    }
}

@Composable
private fun CollectionDialogs(
    dialog: CollectionDialog,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    when (dialog) {
        CollectionDialog.None -> {}

        is CollectionDialog.Rename -> {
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

        is CollectionDialog.ConfirmDelete -> {
            ConfirmDeleteDialog(name = dialog.name, onConfirm = { onConfirm("") }, onDismiss = onDismiss)
        }

        is CollectionDialog.EditNote -> {
            TextInputDialog(
                title = stringResource(R.string.collection_edit_note),
                label = stringResource(R.string.collection_note),
                confirmLabel = stringResource(R.string.favorites_save),
                dismissLabel = stringResource(R.string.favorites_cancel),
                onConfirm = onConfirm,
                onDismiss = onDismiss,
                initialText = dialog.currentNote,
                allowBlank = true,
            )
        }
    }
}

private val previewItems =
    listOf(
        CollectionItem(
            EntryId("spell:hex|xphb"),
            EntrySummary(EntryId("spell:hex|xphb"), Kind.Spell, "Hex", "XPHB", null),
            note = "Concentration",
        ),
        CollectionItem(
            EntryId("spell:eldritch blast|xphb"),
            EntrySummary(EntryId("spell:eldritch blast|xphb"), Kind.Spell, "Eldritch Blast", "XPHB", null),
            note = null,
        ),
        CollectionItem(EntryId("spell:removed|xphb"), entry = null, note = null),
    )

@PreviewLightDark
@Composable
private fun CollectionScreenPreview() {
    FiveeTheme(dynamicColor = false) {
        CollectionScreen(
            state = CollectionUiState(content = CollectionContent.Loaded("My warlock", previewItems)),
            actions = CollectionActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun CollectionScreenEditingPreview() {
    FiveeTheme(dynamicColor = false) {
        CollectionScreen(
            state = CollectionUiState(content = CollectionContent.Loaded("My warlock", previewItems), editing = true),
            actions = CollectionActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun CollectionScreenEmptyPreview() {
    FiveeTheme(dynamicColor = false) {
        CollectionScreen(
            state = CollectionUiState(content = CollectionContent.Loaded("My warlock", emptyList())),
            actions = CollectionActions(),
        )
    }
}
