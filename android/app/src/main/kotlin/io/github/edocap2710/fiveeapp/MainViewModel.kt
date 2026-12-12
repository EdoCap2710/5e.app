package io.github.edocap2710.fiveeapp

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.prefs.AppearancePreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.AppearancePreferencesRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** What the activity needs before it draws: the appearance settings. */
sealed interface MainUiState {
    /** Settings not read yet: the splash screen stays up, so the first frame has the right theme. */
    data object Loading : MainUiState

    data class Ready(
        val appearance: AppearancePreferences,
    ) : MainUiState
}

/** State holder of [MainActivity]: theme, theme mode and device colours for the whole app. */
class MainViewModel(
    repository: AppearancePreferencesRepository,
) : ViewModel() {
    val uiState: StateFlow<MainUiState> =
        repository.appearance
            .map<AppearancePreferences, MainUiState>(MainUiState::Ready)
            .stateIn(viewModelScope, SharingStarted.Eagerly, MainUiState.Loading)
}
