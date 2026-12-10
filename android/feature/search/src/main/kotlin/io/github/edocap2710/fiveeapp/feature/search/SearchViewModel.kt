package io.github.edocap2710.fiveeapp.feature.search

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Everything the search screen shows. */
data class SearchUiState(
    val query: String = "",
)

/**
 * State holder of the search screen.
 *
 * TODO(phase 2): inject `EntryRepository`, debounce [onQueryChange] and expose the results in
 *  [SearchUiState] (an `EntryRepository.search` call per settled query).
 */
class SearchViewModel : ViewModel() {
    private val mutableUiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = mutableUiState.asStateFlow()

    fun onQueryChange(query: String) {
        mutableUiState.update { it.copy(query = query) }
    }
}
