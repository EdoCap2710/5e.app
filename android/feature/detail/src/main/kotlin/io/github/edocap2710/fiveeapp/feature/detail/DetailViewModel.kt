package io.github.edocap2710.fiveeapp.feature.detail

import androidx.lifecycle.ViewModel
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.body.Block
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DetailUiState(
    val entryId: EntryId,
    val blocks: List<Block> = emptyList(),
)

/**
 * State holder of the detail screen for one entry.
 *
 * TODO(phase 2): inject `EntryRepository`, load `getEntry(entryId)` and expose the header, facets
 *  and body in [DetailUiState] with loading and not-found states; spells and monsters get their
 *  own cards, everything else the generic renderer from `:core:render`.
 */
class DetailViewModel(
    entryId: EntryId,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(DetailUiState(entryId = entryId))
    val uiState: StateFlow<DetailUiState> = mutableUiState.asStateFlow()
}
