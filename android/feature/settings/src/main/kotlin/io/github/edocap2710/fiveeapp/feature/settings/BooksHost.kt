package io.github.edocap2710.fiveeapp.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.ui.books.BooksControl
import io.github.edocap2710.fiveeapp.core.ui.books.BooksSheet
import io.github.edocap2710.fiveeapp.core.ui.books.LocalBooksControl
import org.koin.compose.viewmodel.koinViewModel

/**
 * Lets every screen of [content] show and change the books of the app through [LocalBooksControl]; the sheet
 * opens over the screen that asked for it.
 */
@Composable
fun BooksHost(
    viewModel: BooksViewModel = koinViewModel(),
    content: @Composable () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    val shelf = (state as? BooksUiState.Loaded)?.shelf
    CompositionLocalProvider(LocalBooksControl provides BooksControl(shelf) { open = true }, content = content)
    if (open && shelf != null) BooksSheet(shelf = shelf, onChange = viewModel::onChange, onDismiss = { open = false })
}
