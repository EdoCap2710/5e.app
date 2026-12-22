package io.github.edocap2710.fiveeapp.feature.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.prefs.RecentEntriesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.repository.SearchHits
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.EntryId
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
    /** The last pages opened, newest first, of the selected kinds; shown while nothing is typed. */
    val recent: List<EntrySummary> = emptyList(),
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
     * Hits grouped by kind; groups are ordered by their best hit. [groups] have the words in the name, [inText]
     * only in the text. [kinds] are the kinds offered as filter chips: those of the unfiltered hits, plus any
     * selected one.
     */
    data class Found(
        val groups: List<SearchResultGroup>,
        val inText: List<SearchResultGroup> = emptyList(),
        val kinds: List<Kind> = (groups + inText).map { it.kind }.distinct(),
    ) : SearchResults
}

data class SearchResultGroup(
    val kind: Kind,
    val entries: List<EntrySummary>,
)

/**
 * State holder of the search screen: debounces the query, runs the FTS search (contract §3.3) with
 * the edition and enabled-books settings, optionally restricted to some kinds, and groups the hits by kind.
 * Until something is typed it offers the last pages opened.
 * Opened from a kind list, the search starts restricted to [initialKind]; its chip can be cleared.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
class SearchViewModel(
    private val repository: EntryRepository,
    preferences: UserPreferencesRepository,
    private val recentEntries: RecentEntriesRepository,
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
        viewModelScope.launch {
            val opened =
                combine(recentEntries.recent, visibility, ::Pair)
                    .mapLatest { (ids, vis) -> recentRows(ids, vis) }
            combine(opened, kinds) { rows, selected -> rows.filter { selected.isEmpty() || it.kind in selected } }
                .collect { rows -> mutableUiState.update { it.copy(recent = rows) } }
        }
    }

    /** The visible rows of [ids] in their order; two versions of one row are one. */
    private suspend fun recentRows(
        ids: List<EntryId>,
        visibility: ContentVisibility,
    ): List<EntrySummary> {
        val rows = repository.visibleAmong(ids, visibility)
        val rowOf = rows.flatMap { row -> (row.versions.map { it.id } + row.id).map { it to row } }.toMap()
        return ids.mapNotNull(rowOf::get).distinct()
    }

    /** Forgets the pages opened so far. */
    fun onClearRecent() {
        viewModelScope.launch { recentEntries.clear() }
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
        if (hits.all.isEmpty()) {
            return if (repository.isContentAvailable()) {
                SearchResults.NoResults(
                    query,
                )
            } else {
                SearchResults.ContentUnavailable
            }
        }
        val kinds = (hits.all.map { it.kind } + selected).distinct()
        if (selected.isEmpty()) return found(hits, kinds)
        // Search again within the selected kinds, so they get up to RESULT_LIMIT hits of their own.
        val filtered = repository.search(query, visibility, kinds = selected, limit = RESULT_LIMIT)
        return found(filtered, kinds)
    }

    private fun found(
        hits: SearchHits,
        kinds: List<Kind>,
    ) = SearchResults.Found(groupByKind(hits.byName), groupByKind(hits.inText), kinds)

    internal companion object {
        const val DEBOUNCE_MILLIS = 250L
        const val RESULT_LIMIT = 100

        /** Groups ranked hits by kind, keeping the rank order inside each group and between groups. */
        fun groupByKind(hits: List<EntrySummary>): List<SearchResultGroup> =
            hits.groupBy { it.kind }.map { (kind, entries) -> SearchResultGroup(kind, entries) }
    }
}
