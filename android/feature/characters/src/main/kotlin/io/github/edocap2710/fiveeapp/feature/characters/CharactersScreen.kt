package io.github.edocap2710.fiveeapp.feature.characters

import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.ui.component.EntryListRow
import io.github.edocap2710.fiveeapp.core.ui.component.RowPosition
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.component.TextInputDialog
import io.github.edocap2710.fiveeapp.core.ui.component.UndoSnackbarEffect
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.export.ImportAction
import io.github.edocap2710.fiveeapp.feature.characters.portrait.CharacterPortrait
import io.github.edocap2710.fiveeapp.feature.characters.portrait.PortraitPicture
import org.koin.compose.viewmodel.koinViewModel

/** Stateful entry point: binds [CharactersScreen] to its [CharactersViewModel]. */
@Composable
internal fun CharactersRoute(
    onNewCharacter: () -> Unit,
    onOpenDraft: (String) -> Unit,
    onOpenCharacter: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: CharactersViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CharactersScreen(
        state = state,
        onNewCharacter = onNewCharacter,
        onOpenCharacter = onOpenCharacter,
        onRename = viewModel::onRename,
        onDelete = viewModel::onDelete,
        onConfirmRename = viewModel::onConfirmRename,
        onDismissDialog = viewModel::onDismissDialog,
        modifier = modifier,
        onOpenDraft = onOpenDraft,
        onDeleteDraft = viewModel::onDeleteDraft,
        onUndoDelete = viewModel::onUndoDelete,
        onUndoDismissed = viewModel::onUndoDismissed,
        importAction = { ImportAction(onImported = onOpenCharacter) },
    )
}

/**
 * The user's characters: name, species, classes with levels and rules edition; create, rename, delete with undo. The
 * ones left in the builder come first, to go on with or delete.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CharactersScreen(
    state: CharactersUiState,
    onNewCharacter: () -> Unit,
    onOpenCharacter: (Long) -> Unit,
    onRename: (CharacterRow) -> Unit,
    onDelete: (Long) -> Unit,
    onConfirmRename: (String) -> Unit,
    onDismissDialog: () -> Unit,
    modifier: Modifier = Modifier,
    onOpenDraft: (String) -> Unit = {},
    onDeleteDraft: (String) -> Unit = {},
    onUndoDelete: () -> Unit = {},
    onUndoDismissed: () -> Unit = {},
    importAction: @Composable () -> Unit = {},
) {
    val snackbarHostState = remember { SnackbarHostState() }
    UndoSnackbarEffect(
        hostState = snackbarHostState,
        message =
            if (state.draftDeleted) {
                stringResource(R.string.characters_draft_deleted)
            } else {
                state.deleted?.let { stringResource(R.string.characters_deleted, it.name) }
            },
        onUndo = onUndoDelete,
        onDismissed = onUndoDismissed,
    )
    val empty = state.characters.isEmpty() && state.drafts.isEmpty()
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.characters_title)) },
                actions = { importAction() },
                // The app shell already pads the content for the status bar.
                windowInsets = WindowInsets(0.dp),
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState, Modifier.navigationBarsPadding()) },
        floatingActionButton = {
            // The empty state has its own button.
            if (!empty) {
                ExtendedFloatingActionButton(
                    onClick = onNewCharacter,
                    // This button hides its text from accessibility services: the icon carries the label.
                    icon = { Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.characters_new)) },
                    text = { Text(stringResource(R.string.characters_new)) },
                    modifier = Modifier.navigationBarsPadding(),
                )
            }
        },
        contentWindowInsets = WindowInsets(0.dp),
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when {
                state.loading -> {}

                empty -> {
                    EmptyCharacters(onNewCharacter)
                }

                else -> {
                    CharacterList(state, onOpenDraft, onDeleteDraft, onOpenCharacter, onRename, onDelete)
                }
            }
        }
    }
    (state.dialog as? CharactersDialog.Rename)?.let { dialog ->
        TextInputDialog(
            title = stringResource(R.string.characters_rename_title),
            label = stringResource(R.string.characters_name),
            confirmLabel = stringResource(R.string.characters_save),
            dismissLabel = stringResource(R.string.characters_cancel),
            onConfirm = onConfirmRename,
            onDismiss = onDismissDialog,
            initialText = dialog.currentName,
        )
    }
}

@Composable
private fun EmptyCharacters(onNewCharacter: () -> Unit) {
    ScreenPlaceholder(
        title = stringResource(R.string.characters_empty_title),
        message = stringResource(R.string.characters_empty),
        icon = rememberVectorPainter(Icons.Filled.Person),
        action = {
            Button(onClick = onNewCharacter) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(ButtonDefaults.IconSize))
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(stringResource(R.string.characters_new))
            }
        },
    )
}

@Composable
private fun CharacterList(
    state: CharactersUiState,
    onOpenDraft: (String) -> Unit,
    onDeleteDraft: (String) -> Unit,
    onOpen: (Long) -> Unit,
    onRename: (CharacterRow) -> Unit,
    onDelete: (Long) -> Unit,
) {
    val drafts = state.drafts
    val characters = state.characters
    val rows = drafts.size + characters.size
    // Leaves room for the floating button under the last row.
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 8.dp, bottom = 88.dp)) {
        itemsIndexed(drafts, key = { _, row -> row.key }) { index, row ->
            EntryListRow(
                title = row.name.ifBlank { stringResource(R.string.characters_unnamed) },
                onClick = { onOpenDraft(row.key) },
                position = RowPosition.of(index, rows),
                subtitle = "${stringResource(R.string.characters_draft)} · ${rowSubtitle(row.species, row.classes)}",
                leading = { CharacterPortrait(null, row.name, size = 48.dp) },
                source = stringResource(row.edition.labelRes),
                trailing = {
                    IconButton(
                        onClick = { onDeleteDraft(row.key) },
                        modifier = Modifier.align(Alignment.CenterVertically),
                    ) {
                        Icon(
                            Icons.Filled.Delete,
                            contentDescription = stringResource(R.string.characters_draft_delete),
                        )
                    }
                },
            )
        }
        itemsIndexed(characters, key = { _, row -> row.id }) { index, row ->
            EntryListRow(
                title = row.name,
                onClick = if (row.edition == null) null else ({ onOpen(row.id) }),
                position = RowPosition.of(drafts.size + index, rows),
                subtitle = row.subtitle(),
                leading = {
                    CharacterPortrait(row.portrait?.let(PortraitPicture::Saved), row.name, size = 48.dp)
                },
                source = row.edition?.let { stringResource(it.labelRes) },
                trailing = {
                    CharacterMenu(
                        onRename = { onRename(row) },
                        onDelete = { onDelete(row.id) },
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                },
            )
        }
    }
}

/** "Elf · Wizard 1", or what is missing. */
@Composable
private fun CharacterRow.subtitle(): String {
    if (edition == null) return stringResource(R.string.characters_unreadable)
    return rowSubtitle(species, classes)
}

@Composable
private fun rowSubtitle(
    species: String?,
    classes: List<Pair<String, Int>>,
): String {
    val classLabel =
        if (classes.isEmpty()) {
            stringResource(R.string.characters_no_class)
        } else {
            classes.joinToString(" / ") { (name, level) -> "$name $level" }
        }
    return listOfNotNull(species, classLabel).joinToString(" · ")
}

@Composable
private fun CharacterMenu(
    onRename: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier = modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.characters_more_options))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.characters_rename)) },
                onClick = {
                    expanded = false
                    onRename()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.characters_delete)) },
                onClick = {
                    expanded = false
                    onDelete()
                },
            )
        }
    }
}

private val previewCharacters =
    listOf(
        CharacterRow(1, "Elminster", "Human", listOf("Wizard" to 1), RulesEdition.Edition2024),
        CharacterRow(2, "Nim", "Dwarf (Hill)", listOf("Rogue" to 1), RulesEdition.Edition2014),
        CharacterRow(3, "Stranger", null, emptyList(), null),
    )

private val previewDrafts = listOf(DraftRow("a", "", "Elf", listOf("Bard" to 1), RulesEdition.Edition2024))

@PreviewLightDark
@Composable
private fun CharactersScreenPreview() {
    FiveeTheme(dynamicColor = false) {
        CharactersScreen(CharactersUiState(false, previewCharacters, previewDrafts), {}, {}, {}, {}, {}, {})
    }
}

@Preview(widthDp = 900, heightDp = 600)
@Composable
private fun CharactersScreenWidePreview() {
    FiveeTheme(dynamicColor = false) {
        CharactersScreen(CharactersUiState(false, previewCharacters, previewDrafts), {}, {}, {}, {}, {}, {})
    }
}

@PreviewLightDark
@Composable
private fun CharactersScreenEmptyPreview() {
    FiveeTheme(dynamicColor = false) {
        CharactersScreen(CharactersUiState(loading = false), {}, {}, {}, {}, {}, {})
    }
}
