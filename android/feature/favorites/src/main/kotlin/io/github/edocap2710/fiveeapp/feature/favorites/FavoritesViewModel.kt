package io.github.edocap2710.fiveeapp.feature.favorites

import androidx.lifecycle.ViewModel
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class FavoritesUiState(
    val favorites: List<EntrySummary> = emptyList(),
)

/**
 * State holder of the favorites screen.
 *
 * TODO(phase 4): favorites and collections live in a separate user database (so they survive
 *  content updates) that stores entry ids; add it to `:core:data` and expose the list here.
 */
class FavoritesViewModel : ViewModel() {
    private val mutableUiState = MutableStateFlow(FavoritesUiState())
    val uiState: StateFlow<FavoritesUiState> = mutableUiState.asStateFlow()
}
