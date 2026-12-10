package io.github.edocap2710.fiveeapp.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.model.Edition
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val edition: Edition = Edition.Modern,
)

/**
 * State holder of the settings screen.
 *
 * TODO(phase 4): enabled books, theme, and (phase 5) data updates.
 */
class SettingsViewModel(
    private val preferences: UserPreferencesRepository,
) : ViewModel() {
    val uiState: StateFlow<SettingsUiState> =
        preferences.preferences
            .map { SettingsUiState(edition = it.edition) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SettingsUiState())

    fun onEditionSelected(edition: Edition) {
        viewModelScope.launch { preferences.setEdition(edition) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
