package io.github.edocap2710.fiveeapp.feature.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.SourceType
import io.github.edocap2710.fiveeapp.core.ui.books.BookChange
import io.github.edocap2710.fiveeapp.core.ui.books.BookShelf
import io.github.edocap2710.fiveeapp.core.ui.books.bookShelfItems
import io.github.edocap2710.fiveeapp.core.ui.component.ScreenPlaceholder
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import org.koin.compose.viewmodel.koinViewModel
import io.github.edocap2710.fiveeapp.core.ui.R as CoreUiR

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
        onChange = viewModel::onChange,
        onBack = onBack,
        modifier = modifier,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun BooksScreen(
    state: BooksUiState,
    onChange: (BookChange) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(CoreUiR.string.books_title)) },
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
                BookList(shelf = state.shelf, onChange = onChange)
            }
        }
    }
}

@Composable
private fun BookList(
    shelf: BookShelf,
    onChange: (BookChange) -> Unit,
    modifier: Modifier = Modifier,
) {
    // On a wide window the rows keep the settings' readable width, centred; the whole pane still scrolls.
    val hint = stringResource(CoreUiR.string.books_hint)
    BoxWithConstraints(modifier.fillMaxSize()) {
        val side = ((maxWidth - SettingsMaxWidth) / 2).coerceAtLeast(0.dp)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = side, end = side, bottom = 16.dp),
        ) { bookShelfItems(shelf, hint, onChange) }
    }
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
                    BookShelf.of(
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
                        presets = emptyMap(),
                        disabled = setOf("PHB"),
                        preset = null,
                        edition = Edition.Modern,
                    ),
                ),
            onChange = {},
            onBack = {},
        )
    }
}
