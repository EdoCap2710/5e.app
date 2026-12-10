package io.github.edocap2710.fiveeapp.feature.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The entries of one kind loaded so far. */
data class KindListUiState(
    val kind: Kind,
    val entries: List<EntrySummary> = emptyList(),
    /** A page is being loaded. */
    val isLoading: Boolean = true,
    /** Every entry has been loaded. */
    val endReached: Boolean = false,
)

/**
 * State holder of the list of one [kind], sorted by name and loaded a page at a time (keyset
 * paging, [EntryRepository.listByKind]). The list restarts when the edition setting changes.
 */
class KindListViewModel(
    private val kind: Kind,
    private val repository: EntryRepository,
    preferences: UserPreferencesRepository,
    private val pageSize: Int = EntryRepository.DEFAULT_PAGE_SIZE,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(KindListUiState(kind = kind))
    val uiState: StateFlow<KindListUiState> = mutableUiState.asStateFlow()

    private var edition: Edition? = null
    private var pageJob: Job? = null

    init {
        viewModelScope.launch {
            preferences.preferences.map { it.edition }.distinctUntilChanged().collect { newEdition ->
                pageJob?.cancel()
                edition = newEdition
                mutableUiState.value = KindListUiState(kind = kind)
                loadPage()
            }
        }
    }

    /** Called when the user scrolls near the end of the loaded entries. */
    fun onLoadMore() {
        val state = mutableUiState.value
        if (state.isLoading || state.endReached || edition == null) return
        mutableUiState.update { it.copy(isLoading = true) }
        loadPage()
    }

    private fun loadPage() {
        val currentEdition = edition ?: return
        pageJob =
            viewModelScope.launch {
                val after = mutableUiState.value.entries.lastOrNull()
                val page = repository.listByKind(kind, currentEdition, after = after, limit = pageSize)
                mutableUiState.update {
                    it.copy(entries = it.entries + page, isLoading = false, endReached = page.size < pageSize)
                }
            }
    }
}
