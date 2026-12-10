package io.github.edocap2710.fiveeapp.feature.browse

import androidx.lifecycle.ViewModel
import io.github.edocap2710.fiveeapp.core.model.HomeGroup
import io.github.edocap2710.fiveeapp.core.model.Kind
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The kinds shown under one home-screen group. */
data class BrowseGroup(
    val group: HomeGroup,
    val kinds: List<Kind>,
)

data class BrowseUiState(
    val groups: List<BrowseGroup> = emptyList(),
)

/**
 * State holder of the browse screen.
 *
 * TODO(phase 2/3): selecting a kind opens its list (`EntryRepository.listByKind`, paged) with
 *  filter chips; on wide windows the list and the detail share a list-detail scene.
 */
class BrowseViewModel : ViewModel() {
    private val mutableUiState = MutableStateFlow(BrowseUiState(groups = homeGroups()))
    val uiState: StateFlow<BrowseUiState> = mutableUiState.asStateFlow()

    internal companion object {
        /** Browsable kinds grouped as on the home screen (contract §2.2), in declaration order. */
        fun homeGroups(): List<BrowseGroup> =
            HomeGroup.entries.map { group ->
                BrowseGroup(group = group, kinds = Kind.entries.filter { group in it.groups })
            }
    }
}
