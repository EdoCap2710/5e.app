package io.github.edocap2710.fiveeapp.feature.settings

import io.github.edocap2710.fiveeapp.core.data.prefs.AppTheme
import io.github.edocap2710.fiveeapp.core.data.prefs.AppearancePreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.AppearancePreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AppearanceViewModelTest {
    private val repository = FakeAppearance()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun defaultsFollowTheSystemWithTheClassicTheme() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = AppearanceViewModel(repository)
            backgroundScope.launch { viewModel.uiState.collect {} }

            assertEquals(
                AppearancePreferences(ThemeMode.System, AppTheme.Classic, useDeviceColors = false),
                viewModel.uiState.value,
            )
        }

    @Test
    fun selectingAThemeIsStoredAndReflectedInState() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = AppearanceViewModel(repository)
            backgroundScope.launch { viewModel.uiState.collect {} }

            viewModel.onThemeSelected(AppTheme.Grimoire)

            assertEquals(AppTheme.Grimoire, repository.current.value.theme)
            assertEquals(AppTheme.Grimoire, viewModel.uiState.value.theme)
        }

    @Test
    fun selectingAThemeModeIsStoredAndReflectedInState() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = AppearanceViewModel(repository)
            backgroundScope.launch { viewModel.uiState.collect {} }

            viewModel.onThemeModeSelected(ThemeMode.Dark)

            assertEquals(ThemeMode.Dark, repository.current.value.themeMode)
            assertEquals(ThemeMode.Dark, viewModel.uiState.value.themeMode)
        }

    @Test
    fun deviceColorsSwitchIsStoredAndReflectedInState() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = AppearanceViewModel(repository)
            backgroundScope.launch { viewModel.uiState.collect {} }

            viewModel.onUseDeviceColorsChanged(true)

            assertEquals(true, repository.current.value.useDeviceColors)
            assertEquals(true, viewModel.uiState.value.useDeviceColors)
        }

    private class FakeAppearance : AppearancePreferencesRepository {
        val current = MutableStateFlow(AppearancePreferences())
        override val appearance: Flow<AppearancePreferences> = current

        override suspend fun setThemeMode(mode: ThemeMode) {
            current.value = current.value.copy(themeMode = mode)
        }

        override suspend fun setTheme(theme: AppTheme) {
            current.value = current.value.copy(theme = theme)
        }

        override suspend fun setUseDeviceColors(enabled: Boolean) {
            current.value = current.value.copy(useDeviceColors = enabled)
        }
    }
}
