package io.github.edocap2710.fiveeapp.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.prefs.AppTheme
import io.github.edocap2710.fiveeapp.core.data.prefs.AppearancePreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.AppearancePreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** State holder of the "Appearance" section of the settings: theme, theme mode and device colours. */
class AppearanceViewModel(
    private val repository: AppearancePreferencesRepository,
) : ViewModel() {
    val uiState: StateFlow<AppearancePreferences> =
        repository.appearance.stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            AppearancePreferences(),
        )

    fun onThemeModeSelected(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun onThemeSelected(theme: AppTheme) {
        viewModelScope.launch { repository.setTheme(theme) }
    }

    fun onUseDeviceColorsChanged(enabled: Boolean) {
        viewModelScope.launch { repository.setUseDeviceColors(enabled) }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
