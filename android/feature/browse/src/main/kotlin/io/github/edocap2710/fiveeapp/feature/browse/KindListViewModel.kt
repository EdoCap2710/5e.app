package io.github.edocap2710.fiveeapp.feature.browse

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption
import io.github.edocap2710.fiveeapp.core.model.facets.NumRange
import io.github.edocap2710.fiveeapp.feature.browse.filter.FacetCatalog
import io.github.edocap2710.fiveeapp.feature.browse.filter.FacetSpec
import io.github.edocap2710.fiveeapp.feature.browse.filter.sortedFor
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json

/** One facet of the kind with the values available under the current filter. */
data class FacetState(
    val spec: FacetSpec,
    /** Values with their entry counts, in display order; empty when the facet has no values. */
    val options: List<FacetOption> = emptyList(),
)

/** The entries of one kind loaded so far, and the filter they match. */
data class KindListUiState(
    val kind: Kind,
    val entries: List<EntrySummary> = emptyList(),
    /** A page is being loaded. */
    val isLoading: Boolean = true,
    /** Every entry has been loaded. */
    val endReached: Boolean = false,
    val filter: EntryFilter = EntryFilter.None,
    /** Every facet of the kind (contract §6.2), quick ones first. */
    val facets: List<FacetState> = emptyList(),
    /** Number of entries matching [filter]; `null` until counted. */
    val matchCount: Int? = null,
) {
    /** Facets shown as chips above the list. */
    val quickFacets: List<FacetState> get() = facets.filter { it.spec.quick && it.options.isNotEmpty() }

    /** Number of facets with an active condition, for the filter badge. */
    val activeFilterCount: Int get() = filter.activeKeys.size
}

/**
 * State holder of the list of one [kind], sorted by name and loaded a page at a time (keyset
 * paging, [EntryRepository.listByKind]) under the facet filter. The list restarts when the filter,
 * the edition or the enabled books change. The filter is kept in [savedStateHandle], so it
 * survives configuration changes and process death.
 */
class KindListViewModel(
    private val kind: Kind,
    private val savedStateHandle: SavedStateHandle,
    private val repository: EntryRepository,
    preferences: UserPreferencesRepository,
    private val pageSize: Int = EntryRepository.DEFAULT_PAGE_SIZE,
) : ViewModel() {
    private val specs = FacetCatalog.forKind(kind)
    private val filterState = MutableStateFlow(restoreFilter())
    private val mutableUiState =
        MutableStateFlow(
            KindListUiState(kind = kind, filter = filterState.value, facets = specs.map { FacetState(it) }),
        )
    val uiState: StateFlow<KindListUiState> = mutableUiState.asStateFlow()

    private var visibility: ContentVisibility? = null
    private var pageJob: Job? = null

    init {
        viewModelScope.launch {
            val visibilities = preferences.preferences.map { it.visibility }.distinctUntilChanged()
            combine(visibilities, filterState, ::Pair).collectLatest { (newVisibility, filter) ->
                pageJob?.cancel()
                visibility = newVisibility
                mutableUiState.update {
                    it.copy(
                        entries = emptyList(),
                        isLoading = true,
                        endReached = false,
                        filter = filter,
                        matchCount = null,
                    )
                }
                loadPage()
                loadFacets(newVisibility, filter)
            }
        }
    }

    /** Called when the user scrolls near the end of the loaded entries. */
    fun onLoadMore() {
        val state = mutableUiState.value
        if (state.isLoading || state.endReached || visibility == null) return
        mutableUiState.update { it.copy(isLoading = true) }
        loadPage()
    }

    /** A value chip of [key] was tapped (for a flag facet, [value] is `"true"`). */
    fun onToggleValue(
        key: String,
        value: String,
    ) = setFilter(filterState.value.toggle(key, value))

    /** The range of [key] changed; `null` removes it. */
    fun onRangeChange(
        key: String,
        range: NumRange?,
    ) = setFilter(filterState.value.withRange(key, range))

    /** Removes every condition on [key]. */
    fun onClearFacet(key: String) = setFilter(filterState.value.without(key))

    fun onClearAll() = setFilter(EntryFilter.None)

    private fun setFilter(filter: EntryFilter) {
        savedStateHandle[FILTER_KEY] = FilterJson.encodeToString(EntryFilter.serializer(), filter)
        filterState.value = filter
    }

    private fun restoreFilter(): EntryFilter =
        savedStateHandle.get<String>(FILTER_KEY)?.let { saved ->
            runCatching { FilterJson.decodeFromString(EntryFilter.serializer(), saved) }.getOrNull()
        } ?: EntryFilter.None

    private suspend fun loadFacets(
        visibility: ContentVisibility,
        filter: EntryFilter,
    ) {
        if (specs.isEmpty()) {
            mutableUiState.update { it.copy(matchCount = null) }
            return
        }
        val count = repository.countMatching(kind, visibility, filter)
        val options = repository.facetOptions(kind, specs.map { it.key }.toSet(), visibility, filter)
        mutableUiState.update { state ->
            state.copy(
                matchCount = count,
                facets = specs.map { spec -> FacetState(spec, options[spec.key].orEmpty().sortedFor(spec)) },
            )
        }
    }

    private fun loadPage() {
        val currentVisibility = visibility ?: return
        val filter = filterState.value
        pageJob =
            viewModelScope.launch {
                val after = mutableUiState.value.entries.lastOrNull()
                val page = repository.listByKind(kind, currentVisibility, filter, after = after, limit = pageSize)
                mutableUiState.update {
                    it.copy(entries = it.entries + page, isLoading = false, endReached = page.size < pageSize)
                }
            }
    }

    internal companion object {
        const val FILTER_KEY = "filter"
        private val FilterJson = Json { ignoreUnknownKeys = true }
    }
}
