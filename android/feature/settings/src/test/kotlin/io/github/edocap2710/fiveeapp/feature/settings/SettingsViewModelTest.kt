package io.github.edocap2710.fiveeapp.feature.settings

import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.model.Edition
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
class SettingsViewModelTest {
    private val repository = FakePreferences()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun selectingAnEditionIsStoredAndReflectedInState() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = SettingsViewModel(repository)
            backgroundScope.launch { viewModel.uiState.collect {} }

            assertEquals(Edition.Modern, viewModel.uiState.value.edition)
            viewModel.onEditionSelected(Edition.Classic)

            assertEquals(Edition.Classic, repository.current.value.edition)
            assertEquals(Edition.Classic, viewModel.uiState.value.edition)
        }

    private class FakePreferences : UserPreferencesRepository {
        val current = MutableStateFlow(UserPreferences())
        override val preferences: Flow<UserPreferences> = current

        override suspend fun setEdition(edition: Edition) {
            current.value = current.value.copy(edition = edition)
        }
    }
}
