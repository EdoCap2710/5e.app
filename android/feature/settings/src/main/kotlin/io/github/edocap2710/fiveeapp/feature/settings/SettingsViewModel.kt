package io.github.edocap2710.fiveeapp.feature.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.image.ImageSettingsRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.update.DataUpdateRepository
import io.github.edocap2710.fiveeapp.core.data.update.DataUpdateState
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.image.ImageLoading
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
    /** Installed data, update settings and the state of the last or running check. */
    val data: DataUpdateState = DataUpdateState(),
    /** The "Load images" setting. */
    val imageLoading: ImageLoading = ImageLoading.Default,
) {
    val dataStatus: DataUpdateStatus get() = data.status()
}

/** State holder of the settings screen; the appearance section has its own [AppearanceViewModel]. */
class SettingsViewModel(
    private val preferences: UserPreferencesRepository,
    repository: EntryRepository,
    private val dataUpdates: DataUpdateRepository,
    private val images: ImageSettingsRepository,
) : ViewModel() {
    private val sourceIds = flow { emit(repository.sources().map { it.id }.toSet()) }

    val uiState: StateFlow<SettingsUiState> =
        combine(
            preferences.preferences,
            sourceIds.onStart { emit(emptySet()) },
            dataUpdates.state.onStart { emit(DataUpdateState()) },
            images.loading.onStart { emit(ImageLoading.Default) },
        ) { prefs, ids, data, imageLoading ->
            SettingsUiState(
                edition = prefs.edition,
                totalBooks = ids.size.takeIf { it > 0 },
                enabledBooks = (ids - prefs.disabledSources).size.takeIf { ids.isNotEmpty() },
                data = data,
                imageLoading = imageLoading,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), SettingsUiState())

    fun onEditionSelected(edition: Edition) {
        viewModelScope.launch { preferences.setEdition(edition) }
    }

    fun onImageLoadingSelected(loading: ImageLoading) {
        viewModelScope.launch { images.setLoading(loading) }
    }

    fun onAutomaticUpdatesChanged(enabled: Boolean) {
        viewModelScope.launch { dataUpdates.setAutomatic(enabled) }
    }

    fun onWifiOnlyChanged(enabled: Boolean) {
        viewModelScope.launch { dataUpdates.setWifiOnly(enabled) }
    }

    fun onCheckNow() {
        dataUpdates.checkNow()
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
