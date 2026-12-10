package io.github.edocap2710.fiveeapp.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.header.Header
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetailUiState(
    val entryId: EntryId,
    val content: DetailContent = DetailContent.Loading,
    /** Visible entries that link to this one. */
    val referencedBy: List<EntrySummary> = emptyList(),
    /**
     * An entry the screen must open (a tapped link, resolved per contract §2.6). The screen
     * navigates and then calls [DetailViewModel.onNavigationHandled].
     */
    val pendingNavigation: EntryId? = null,
)

sealed interface DetailContent {
    data object Loading : DetailContent

    /** The id is not in the database (or there is no database). */
    data object NotFound : DetailContent

    data class Loaded(
        val name: String,
        val kind: Kind,
        val source: String,
        val page: Int?,
        val edition: Edition,
        val header: Header,
        val blocks: List<Block>,
    ) : DetailContent
}

/** State holder of the detail page of one entry. */
class DetailViewModel(
    private val entryId: EntryId,
    private val repository: EntryRepository,
    private val preferences: UserPreferencesRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow(DetailUiState(entryId = entryId))
    val uiState: StateFlow<DetailUiState> = mutableUiState.asStateFlow()

    init {
        viewModelScope.launch {
            val entry = repository.getEntry(entryId)
            val content =
                if (entry == null) {
                    DetailContent.NotFound
                } else {
                    DetailContent.Loaded(
                        name = entry.name,
                        kind = entry.kind,
                        source = entry.source,
                        page = entry.page,
                        edition = entry.edition,
                        header = entry.header,
                        blocks = entry.body.blocks,
                    )
                }
            mutableUiState.update { it.copy(content = content) }
        }
        viewModelScope.launch {
            preferences.preferences.map { it.edition }.distinctUntilChanged().collectLatest { edition ->
                val referencedBy = repository.referencedBy(entryId, edition)
                mutableUiState.update { it.copy(referencedBy = referencedBy) }
            }
        }
    }

    /** A link to [target] was tapped; opens it, or its visible reprint when it is hidden. */
    fun onLinkClick(target: EntryId) {
        viewModelScope.launch {
            val edition = preferences.preferences.first().edition
            val resolved = repository.resolveLink(target, edition)
            mutableUiState.update { it.copy(pendingNavigation = resolved) }
        }
    }

    fun onNavigationHandled() {
        mutableUiState.update { it.copy(pendingNavigation = null) }
    }
}
