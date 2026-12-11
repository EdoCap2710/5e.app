package io.github.edocap2710.fiveeapp.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.Edition
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val edition: Edition = Edition.Modern,
    /** Books in the content database; `null` until known. */
    val totalBooks: Int? = null,
    /** Books in the content database that are turned on. */
    val enabledBooks: Int? = null,
)

/**
 * State holder of the settings screen.
 *
 * TODO: theme, and (phase 5) data updates.
 */
class SettingsViewModel(
    private val preferences: UserPreferencesRepository,
    repository: EntryRepository,
) : ViewModel() {
    private val sourceIds = flow { emit(repository.sources().map { it.id }.toSet()) }

    val uiState: StateFlow<SettingsUiState> =
        combine(preferences.preferences, sourceIds.onStart { emit(emptySet()) }) { prefs, ids ->
            SettingsUiState(
                edition = prefs.edition,
                totalBooks = ids.size.takeIf { it > 0 },
                enabledBooks = (ids - prefs.disabledSources).size.takeIf { ids.isNotEmpty() },
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SettingsUiState())

    fun onEditionSelected(edition: Edition) {
        viewModelScope.launch { preferences.setEdition(edition) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
