package io.github.edocap2710.fiveeapp.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.prefs.BookPresetRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.ui.books.BookChange
import io.github.edocap2710.fiveeapp.core.ui.books.BookShelf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface BooksUiState {
    data object Loading : BooksUiState

    /** The app has no content database, so there are no books to choose. */
    data object ContentUnavailable : BooksUiState

    data class Loaded(
        val shelf: BookShelf,
    ) : BooksUiState
}

/**
 * State holder of the books of the app, on their own screen and in the sheet the lists open: every source of
 * the content database with a switch each, and the presets. The choice is stored as the set of disabled sources.
 */
class BooksViewModel(
    private val repository: EntryRepository,
    private val preferences: UserPreferencesRepository,
    private val presets: BookPresetRepository,
) : ViewModel() {
    private class Content(
        val books: List<SourceBook>,
        val presets: Map<BookPreset, List<SourceBook>>,
    )

    private val content = MutableStateFlow<Content?>(null)

    val uiState: StateFlow<BooksUiState> =
        combine(content, preferences.preferences, presets.selected) { content, prefs, preset ->
            when {
                content == null -> {
                    BooksUiState.Loading
                }

                content.books.isEmpty() -> {
                    BooksUiState.ContentUnavailable
                }

                else -> {
                    BooksUiState.Loaded(
                        BookShelf.of(content.books, content.presets, prefs.disabledSources, preset, prefs.edition),
                    )
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), BooksUiState.Loading)

    init {
        viewModelScope.launch { content.value = Content(repository.sources(), presets.contents()) }
    }

    fun onChange(change: BookChange) {
        viewModelScope.launch {
            when (change) {
                is BookChange.Preset -> {
                    presets.apply(change.preset)
                }

                is BookChange.Toggle -> {
                    preferences.updateDisabledSources { if (change.enabled) it - change.id else it + change.id }
                }

                BookChange.All -> {
                    preferences.updateDisabledSources { emptySet() }
                }

                BookChange.None -> {
                    val all =
                        content.value
                            ?.books
                            .orEmpty()
                            .map { it.id }
                            .toSet()
                    preferences.updateDisabledSources { all }
                }
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
