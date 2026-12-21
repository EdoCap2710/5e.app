package io.github.edocap2710.fiveeapp.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.SourceType
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.koin.compose.viewmodel.koinViewModel

/** Events of the books screen. */
internal data class BooksActions(
    val onToggle: (id: String, enabled: Boolean) -> Unit = { _, _ -> },
    val onSelectAll: () -> Unit = {},
    val onSelectNone: () -> Unit = {},
    val onPreset: (BookPreset) -> Unit = {},
)

/** Stateful entry point: binds [BooksScreen] to its [BooksViewModel]. */
@Composable
internal fun BooksRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BooksViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    BooksScreen(
        state = state,
        actions =
            BooksActions(
                onToggle = viewModel::onToggle,
                onSelectAll = viewModel::onSelectAll,
                onSelectNone = viewModel::onSelectNone,
                onPreset = viewModel::onPreset,
            ),
        onBack = onBack,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BooksScreen(
    state: BooksUiState,
    actions: BooksActions,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.settings_books)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.settings_books_back),
                    )
                }
            },
            // The app shell already pads the content for the status bar.
            windowInsets = WindowInsets(0.dp),
        )
        when (state) {
            BooksUiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            BooksUiState.ContentUnavailable -> {
                ScreenPlaceholder(
                    title = stringResource(R.string.settings_books_no_content_title),
                    message = stringResource(R.string.settings_books_no_content),
                )
            }

            is BooksUiState.Loaded -> {
                BookList(state = state, actions = actions)
            }
        }
    }
}

@Composable
private fun BookList(
    state: BooksUiState.Loaded,
    actions: BooksActions,
    modifier: Modifier = Modifier,
) {
    // On a wide window the rows keep the settings' readable width, centred; the whole pane still scrolls.
    BoxWithConstraints(modifier.fillMaxSize()) {
        val side = ((maxWidth - SettingsMaxWidth) / 2).coerceAtLeast(0.dp)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = side, end = side, bottom = 16.dp),
        ) { bookListItems(state, actions) }
    }
}

private fun LazyListScope.bookListItems(
    state: BooksUiState.Loaded,
    actions: BooksActions,
) {
    item(key = "summary") {
        Column(modifier = Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text =
                    pluralStringResource(
                        R.plurals.settings_books_summary,
                        state.totalCount,
                        state.enabledCount,
                        state.totalCount,
                    ),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = stringResource(R.string.settings_books_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (state.presets.isNotEmpty()) {
        item(key = "presets") {
            BookPresets(
                presets = state.presets,
                selected = state.preset,
                edition = state.edition,
                onPreset = actions.onPreset,
            )
        }
    }
    item(key = "all-or-none") { AllOrNoneRow(actions = actions) }
    state.sections.forEach { section ->
        item(key = "section-${section.edition.id}-${section.type}") {
            Text(
                text =
                    stringResource(
                        R.string.settings_books_section,
                        section.edition.id,
                        stringResource(section.type.labelRes),
                    ),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp).semantics { heading() },
            )
        }
        items(section.books, key = { it.book.id }) { row -> BookItem(row = row, onToggle = actions.onToggle) }
    }
}

@Composable
private fun AllOrNoneRow(
    actions: BooksActions,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth().padding(vertical = 8.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            AssistChip(
                onClick = actions.onSelectAll,
                label = { Text(stringResource(R.string.settings_books_select_all)) },
            )
        }
        item {
            AssistChip(
                onClick = actions.onSelectNone,
                label = { Text(stringResource(R.string.settings_books_select_none)) },
            )
        }
    }
}

@Composable
private fun BookItem(
    row: BookRow,
    onToggle: (String, Boolean) -> Unit,
) {
    ListItem(
        modifier =
            Modifier.toggleable(
                value = row.enabled,
                role = Role.Switch,
                onValueChange = { onToggle(row.book.id, it) },
            ),
        supportingContent = {
            Text(
                stringResource(
                    R.string.settings_books_details,
                    row.book.abbreviation,
                    pluralStringResource(R.plurals.settings_books_entries, row.book.entryCount, row.book.entryCount),
                ),
            )
        },
        trailingContent = { Switch(checked = row.enabled, onCheckedChange = null) },
    ) {
        Text(row.book.name)
    }
}

private val SourceType.labelRes: Int
    get() =
        when (this) {
            SourceType.Core -> R.string.settings_books_type_core
            SourceType.Supplement -> R.string.settings_books_type_supplement
            SourceType.Setting -> R.string.settings_books_type_setting
            SourceType.Adventure -> R.string.settings_books_type_adventure
            SourceType.Screen -> R.string.settings_books_type_screen
            SourceType.Other -> R.string.settings_books_type_other
        }

private fun previewBook(
    id: String,
    name: String,
    edition: Edition,
    type: SourceType,
) = SourceBook(id, name, id, edition, null, type, 100)

@PreviewLightDark
@Composable
private fun BooksScreenPreview() {
    FiveeTheme(dynamicColor = false) {
        BooksScreen(
            state =
                BooksUiState.Loaded(
                    BooksViewModel.sections(
                        listOf(
                            previewBook("XPHB", "Player's Handbook (2024)", Edition.Modern, SourceType.Core),
                            previewBook("XDMG", "Dungeon Master's Guide (2024)", Edition.Modern, SourceType.Core),
                            previewBook("PHB", "Player's Handbook (2014)", Edition.Classic, SourceType.Core),
                            previewBook(
                                "XGE",
                                "Xanathar's Guide to Everything",
                                Edition.Classic,
                                SourceType.Supplement,
                            ),
                        ),
                        disabled = setOf("PHB"),
                    ),
                ),
            actions = BooksActions(),
            onBack = {},
        )
    }
}
