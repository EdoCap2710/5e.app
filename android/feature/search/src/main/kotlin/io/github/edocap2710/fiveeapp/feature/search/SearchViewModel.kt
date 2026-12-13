package io.github.edocap2710.fiveeapp.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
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
    /** Kinds the results are restricted to; empty means every kind. */
    val selectedKinds: Set<Kind> = emptySet(),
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

    /**
     * Hits grouped by kind; groups are ordered by their best hit. [kinds] are the kinds offered as
     * filter chips: those of the unfiltered hits, plus any selected one.
     */
    data class Found(
        val groups: List<SearchResultGroup>,
        val kinds: List<Kind> = groups.map { it.kind },
    ) : SearchResults
}

data class SearchResultGroup(
    val kind: Kind,
    val entries: List<EntrySummary>,
)

/**
 * State holder of the search screen: debounces the query, runs the FTS search (contract §3.3) with
 * the edition and enabled-books settings, optionally restricted to some kinds, and groups the hits by kind.
 * Opened from a kind list, the search starts restricted to [initialKind]; its chip can be cleared.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val repository: EntryRepository,
    preferences: UserPreferencesRepository,
    private val debounceMillis: Long = DEBOUNCE_MILLIS,
    initialKind: Kind? = null,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(SearchUiState(selectedKinds = setOfNotNull(initialKind)))
    val uiState: StateFlow<SearchUiState> = mutableUiState.asStateFlow()

    init {
        val query =
            mutableUiState
                .map { it.query.trim() }
                .distinctUntilChanged()
                .debounce { if (it.isEmpty()) 0L else debounceMillis }
        val visibility = preferences.preferences.map { it.visibility }.distinctUntilChanged()
        val kinds = mutableUiState.map { it.selectedKinds }.distinctUntilChanged()
        viewModelScope.launch {
            combine(query, visibility, kinds, ::Triple)
                .mapLatest { (text, vis, selected) -> search(text, vis, selected) }
                .collect { results -> mutableUiState.update { it.copy(results = results) } }
        }
    }

    fun onQueryChange(query: String) {
        mutableUiState.update { it.copy(query = query) }
    }

    /** A kind filter chip was tapped: adds or removes [kind] from the restriction. */
    fun onKindToggle(kind: Kind) {
        mutableUiState.update {
            it.copy(selectedKinds = if (kind in it.selectedKinds) it.selectedKinds - kind else it.selectedKinds + kind)
        }
    }

    fun onClearKinds() {
        mutableUiState.update { it.copy(selectedKinds = emptySet()) }
    }

    private suspend fun search(
        query: String,
        visibility: ContentVisibility,
        selected: Set<Kind>,
    ): SearchResults {
        if (query.isEmpty()) return SearchResults.Idle
        val hits = repository.search(query, visibility, limit = RESULT_LIMIT)
        if (hits.isEmpty()) {
            return if (repository.isContentAvailable()) {
                SearchResults.NoResults(
                    query,
                )
            } else {
                SearchResults.ContentUnavailable
            }
        }
        val kinds = (hits.map { it.kind } + selected).distinct()
        if (selected.isEmpty()) return SearchResults.Found(groupByKind(hits), kinds)
        // Search again within the selected kinds, so they get up to RESULT_LIMIT hits of their own.
        val filtered = repository.search(query, visibility, kinds = selected, limit = RESULT_LIMIT)
        return SearchResults.Found(groupByKind(filtered), kinds)
    }

    internal companion object {
        const val DEBOUNCE_MILLIS = 250L
        const val RESULT_LIMIT = 100

        /** Groups ranked hits by kind, keeping the rank order inside each group and between groups. */
        fun groupByKind(hits: List<EntrySummary>): List<SearchResultGroup> =
            hits.groupBy { it.kind }.map { (kind, entries) -> SearchResultGroup(kind, entries) }
    }
}
