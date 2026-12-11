package io.github.edocap2710.fiveeapp.feature.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.HomeGroup
import io.github.edocap2710.fiveeapp.core.model.Kind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** One browsable kind and how many entries it has under the current edition and enabled books. */
data class BrowseKind(
    val kind: Kind,
    val count: Int,
)

/** The kinds shown under one home-screen group. */
data class BrowseGroup(
    val group: HomeGroup,
    val kinds: List<BrowseKind>,
)

sealed interface BrowseUiState {
    data object Loading : BrowseUiState

    /** The app has no content database. */
    data object ContentUnavailable : BrowseUiState

    /** Home groups with their non-empty kinds; groups without entries are left out. */
    data class Groups(
        val groups: List<BrowseGroup>,
    ) : BrowseUiState
}

/** State holder of the browse home: kinds grouped as on the home screen, with entry counts. */
class BrowseViewModel(
    private val repository: EntryRepository,
    preferences: UserPreferencesRepository,
) : ViewModel() {
    private val mutableUiState = MutableStateFlow<BrowseUiState>(BrowseUiState.Loading)
    val uiState: StateFlow<BrowseUiState> = mutableUiState.asStateFlow()

    init {
        viewModelScope.launch {
            preferences.preferences.map { it.visibility }.distinctUntilChanged().collectLatest { visibility ->
                mutableUiState.value =
                    if (!repository.isContentAvailable()) {
                        BrowseUiState.ContentUnavailable
                    } else {
                        BrowseUiState.Groups(homeGroups(repository.countByKind(visibility)))
                    }
            }
        }
    }

    internal companion object {
        /**
         * Browsable kinds with at least one entry, grouped as on the home screen (contract §2.2), in
         * declaration order. A kind listed in two groups (items) appears in both.
         */
        fun homeGroups(counts: Map<Kind, Int>): List<BrowseGroup> =
            HomeGroup.entries
                .map { group ->
                    val kinds =
                        Kind.entries
                            .filter { group in it.groups }
                            .mapNotNull { kind -> counts[kind]?.takeIf { it > 0 }?.let { BrowseKind(kind, it) } }
                    BrowseGroup(group = group, kinds = kinds)
                }.filter { it.kinds.isNotEmpty() }
    }
}
