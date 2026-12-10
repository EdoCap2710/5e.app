package io.github.edocap2710.fiveeapp.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Everything the search screen shows. */
data class SearchUiState(
    val query: String = "",
    val results: SearchResults = SearchResults.Idle,
)

/** The result area below the search field. */
sealed interface SearchResults {
    /** Nothing typed yet. */
    data object Idle : SearchResults

    /** The app has no content database. */
    data object ContentUnavailable : SearchResults

    /** The settled [query] matched nothing. */
    data class NoResults(
        val query: String,
    ) : SearchResults

    /** Hits grouped by kind; groups are ordered by their best hit. */
    data class Found(
        val groups: List<SearchResultGroup>,
    ) : SearchResults
}

data class SearchResultGroup(
    val kind: Kind,
    val entries: List<EntrySummary>,
)

/**
 * State holder of the search screen: debounces the query, runs the FTS search (contract §3.3) with
 * the edition setting, and groups the hits by kind.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val repository: EntryRepository,
    preferences: UserPreferencesRepository,
    private val debounceMillis: Long = DEBOUNCE_MILLIS,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = mutableUiState.asStateFlow()

    init {
        val query =
            mutableUiState
                .map { it.query.trim() }
                .distinctUntilChanged()
                .debounce { if (it.isEmpty()) 0L else debounceMillis }
        val edition = preferences.preferences.map { it.edition }.distinctUntilChanged()
        viewModelScope.launch {
            combine(query, edition, ::Pair)
                .mapLatest { (text, ed) -> search(text, ed) }
                .collect { results -> mutableUiState.update { it.copy(results = results) } }
        }
    }

    fun onQueryChange(query: String) {
        mutableUiState.update { it.copy(query = query) }
    }

    private suspend fun search(
        query: String,
        edition: Edition,
    ): SearchResults {
        if (query.isEmpty()) return SearchResults.Idle
        val hits = repository.search(query, edition, limit = RESULT_LIMIT)
        return when {
            hits.isNotEmpty() -> SearchResults.Found(groupByKind(hits))
            !repository.isContentAvailable() -> SearchResults.ContentUnavailable
            else -> SearchResults.NoResults(query)
        }
    }

    internal companion object {
        const val DEBOUNCE_MILLIS = 250L
        const val RESULT_LIMIT = 100

        /** Groups ranked hits by kind, keeping the rank order inside each group and between groups. */
        fun groupByKind(hits: List<EntrySummary>): List<SearchResultGroup> =
            hits.groupBy { it.kind }.map { (kind, entries) -> SearchResultGroup(kind, entries) }
    }
}
