package io.github.edocap2710.fiveeapp.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.prefs.BookPresetRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.SourceType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** One book with its switch. */
data class BookRow(
    val book: SourceBook,
    val enabled: Boolean,
)

/** The books of one edition and type, e.g. "2024 · Core rulebooks". */
data class BookSection(
    val edition: Edition,
    val type: SourceType,
    val books: List<BookRow>,
)

sealed interface BooksUiState {
    data object Loading : BooksUiState

    /** The app has no content database, so there are no books to choose. */
    data object ContentUnavailable : BooksUiState

    data class Loaded(
        val sections: List<BookSection>,
        /** What each preset turns on. */
        val presets: Map<BookPreset, List<SourceBook>> = emptyMap(),
        /** The preset in use; `null` when the user chose the books one by one. */
        val preset: BookPreset? = null,
        /** The rules edition in use. */
        val edition: Edition = Edition.Modern,
    ) : BooksUiState {
        val enabledCount: Int get() = sections.sumOf { section -> section.books.count { it.enabled } }
        val totalCount: Int get() = sections.sumOf { it.books.size }
    }
}

/**
 * State holder of the books screen: every source of the content database, grouped by edition
 * (2024 first) and type, with a switch each. The choice is stored as the set of disabled sources.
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
                        sections = sections(content.books, prefs.disabledSources),
                        presets = content.presets,
                        preset = preset,
                        edition = prefs.edition,
                    )
                }
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), BooksUiState.Loading)

    init {
        viewModelScope.launch { content.value = Content(repository.sources(), presets.contents()) }
    }

    fun onToggle(
        id: String,
        enabled: Boolean,
    ) = update { disabled -> if (enabled) disabled - id else disabled + id }

    fun onSelectAll() = update { emptySet() }

    fun onSelectNone() = update { allIds().toSet() }

    fun onPreset(preset: BookPreset) {
        viewModelScope.launch { presets.apply(preset) }
    }

    private fun allIds(): List<String> =
        content.value
            ?.books
            .orEmpty()
            .map { it.id }

    private fun update(change: (Set<String>) -> Set<String>) {
        viewModelScope.launch { preferences.updateDisabledSources(change) }
    }

    internal companion object {
        private const val STOP_TIMEOUT_MILLIS = 5_000L

        /** Groups [books] by edition (2024 first), then type in [SourceType] order; books by name. */
        fun sections(
            books: List<SourceBook>,
            disabled: Set<String>,
        ): List<BookSection> =
            books
                .groupBy { it.edition to it.type }
                .toSortedMap(
                    compareByDescending<Pair<Edition, SourceType>> { it.first.id }.thenBy { it.second.ordinal },
                ).map { (group, members) ->
                    BookSection(
                        edition = group.first,
                        type = group.second,
                        books =
                            members
                                .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })
                                .map { BookRow(it, it.id !in disabled) },
                    )
                }
    }
}
