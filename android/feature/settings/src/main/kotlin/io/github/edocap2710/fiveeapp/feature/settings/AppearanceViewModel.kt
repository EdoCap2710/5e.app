package io.github.edocap2710.fiveeapp.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.prefs.AppLanguage
import io.github.edocap2710.fiveeapp.core.data.prefs.AppLanguageRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.AppTheme
import io.github.edocap2710.fiveeapp.core.data.prefs.AppearancePreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.AppearancePreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.ThemeMode
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** What the "Appearance" section shows: the app's language and its look. */
data class AppearanceUiState(
    val language: AppLanguage = AppLanguage.System,
    val preferences: AppearancePreferences = AppearancePreferences(),
)

/** State holder of the "Appearance" section of the settings: language, theme, theme mode and device colours. */
class AppearanceViewModel(
    private val repository: AppearancePreferencesRepository,
    private val languages: AppLanguageRepository,
) : ViewModel() {
    val uiState: StateFlow<AppearanceUiState> =
        combine(languages.language, repository.appearance, ::AppearanceUiState).stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            AppearanceUiState(),
        )

    /** Applies at once: the activity is recreated in the new language, with its navigation kept. */
    fun onLanguageSelected(language: AppLanguage) {
        languages.setLanguage(language)
    }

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
