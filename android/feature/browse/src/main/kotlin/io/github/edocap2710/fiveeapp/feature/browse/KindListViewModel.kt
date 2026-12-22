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
import io.github.edocap2710.fiveeapp.core.model.facets.EntrySort
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption
import io.github.edocap2710.fiveeapp.core.model.facets.NumRange
import io.github.edocap2710.fiveeapp.core.ui.filter.FacetCatalog
import io.github.edocap2710.fiveeapp.core.ui.filter.FacetState
import io.github.edocap2710.fiveeapp.core.ui.filter.updated
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json

/** The entries of one kind that match the filter, in the order chosen. */
data class KindListUiState(
    val kind: Kind,
    val entries: List<EntrySummary> = emptyList(),
    val isLoading: Boolean = true,
    val filter: EntryFilter = EntryFilter.None,
    val sort: EntrySort = EntrySort.ByName,
    /** Every facet of the kind (contract §6.2), quick ones first. */
    val facets: List<FacetState> = emptyList(),
) {
    /** Number of entries matching [filter]; `null` until they are loaded. */
    val matchCount: Int? get() = entries.size.takeUnless { isLoading }

    /** Facets shown as chips above the list. */
    val quickFacets: List<FacetState> get() = facets.filter { it.spec.quick && it.options.isNotEmpty() }

    /** Number of facets with an active condition, for the filter badge. */
    val activeFilterCount: Int get() = filter.activeKeys.size
}

/**
 * State holder of the list of one [kind] under the facet filter and in the order chosen. The list
 * restarts when one of them, the edition or the enabled books change. The filter and the order are kept in
 * [savedStateHandle], so they survive configuration changes and process death.
 */
class KindListViewModel(
    private val kind: Kind,
    private val savedStateHandle: SavedStateHandle,
    private val repository: EntryRepository,
    preferences: UserPreferencesRepository,
) : ViewModel() {
    private val specs = FacetCatalog.forKind(kind)
    private val conditions =
        MutableStateFlow(
            Conditions(
                filter = restored(FILTER_KEY, EntryFilter.serializer()) ?: EntryFilter.None,
                sort = restored(SORT_KEY, EntrySort.serializer()) ?: EntrySort.ByName,
            ),
        )
    private val mutableUiState =
        MutableStateFlow(
            KindListUiState(
                kind = kind,
                filter = conditions.value.filter,
                sort = conditions.value.sort,
                facets = specs.map { FacetState(it) },
            ),
        )
    val uiState: StateFlow<KindListUiState> = mutableUiState.asStateFlow()

    private data class Conditions(
        val filter: EntryFilter,
        val sort: EntrySort,
    )

    init {
        viewModelScope.launch {
            val visibilities = preferences.preferences.map { it.visibility }.distinctUntilChanged()
            combine(visibilities, conditions, ::Pair).collectLatest { (visibility, conditions) ->
                val (filter, sort) = conditions
                mutableUiState.update {
                    it.copy(entries = emptyList(), isLoading = true, filter = filter, sort = sort)
                }
                val entries = repository.listByKind(kind, visibility, filter, sort)
                mutableUiState.update { it.copy(entries = entries, isLoading = false) }
                loadFacets(visibility, filter)
            }
        }
    }

    /** Another order was picked. */
    fun onSort(sort: EntrySort) {
        savedStateHandle[SORT_KEY] = SavedJson.encodeToString(EntrySort.serializer(), sort)
        conditions.update { it.copy(sort = sort) }
    }

    /** A value chip of [key] was tapped (for a flag facet, [value] is `"true"`). */
    fun onToggleValue(
        key: String,
        value: String,
    ) = setFilter(conditions.value.filter.toggle(key, value))

    /** The range of [key] changed; `null` removes it. */
    fun onRangeChange(
        key: String,
        range: NumRange?,
    ) = setFilter(conditions.value.filter.withRange(key, range))

    /** Removes every condition on [key]. */
    fun onClearFacet(key: String) = setFilter(conditions.value.filter.without(key))

    fun onClearAll() = setFilter(EntryFilter.None)

    private fun setFilter(filter: EntryFilter) {
        savedStateHandle[FILTER_KEY] = SavedJson.encodeToString(EntryFilter.serializer(), filter)
        conditions.update { it.copy(filter = filter) }
    }

    private fun <T> restored(
        key: String,
        serializer: KSerializer<T>,
    ): T? =
        savedStateHandle.get<String>(key)?.let { saved ->
            runCatching { SavedJson.decodeFromString(serializer, saved) }.getOrNull()
        }

    private suspend fun loadFacets(
        visibility: ContentVisibility,
        filter: EntryFilter,
    ) {
        if (specs.isEmpty()) return
        val options = repository.facetOptions(kind, specs.map { it.key }.toSet(), visibility, filter)
        mutableUiState.update { state ->
            state.copy(facets = state.facets.map { it.updated(options[it.spec.key].orEmpty(), filter) })
        }
    }

    internal companion object {
        const val FILTER_KEY = "filter"
        const val SORT_KEY = "sort"
        private val SavedJson = Json { ignoreUnknownKeys = true }
    }
}
