package io.github.edocap2710.fiveeapp.feature.settings

import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferences
import io.github.edocap2710.fiveeapp.core.data.update.DataUpdateSettings
import io.github.edocap2710.fiveeapp.core.data.update.DataUpdateState
import io.github.edocap2710.fiveeapp.core.data.update.UpdateOutcome
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.SourceType
import io.github.edocap2710.fiveeapp.core.model.image.ImageLoading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
    private val images = FakeImageSettings()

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
            val viewModel = SettingsViewModel(repository, FakeEntryRepository(), FakeDataUpdates(), images)
            backgroundScope.launch { viewModel.uiState.collect {} }

            assertEquals(Edition.Modern, viewModel.uiState.value.edition)
            viewModel.onEditionSelected(Edition.Classic)

            assertEquals(Edition.Classic, repository.current.value.edition)
            assertEquals(Edition.Classic, viewModel.uiState.value.edition)
        }

    @Test
    fun imageLoadingDefaultsToWifiOnlyAndSelectionIsStored() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = SettingsViewModel(repository, FakeEntryRepository(), FakeDataUpdates(), images)
            backgroundScope.launch { viewModel.uiState.collect {} }

            assertEquals(ImageLoading.WifiOnly, viewModel.uiState.value.imageLoading)
            viewModel.onImageLoadingSelected(ImageLoading.Never)

            assertEquals(ImageLoading.Never, images.loading.value)
            assertEquals(ImageLoading.Never, viewModel.uiState.value.imageLoading)
        }

    @Test
    fun booksSummaryCountsTheEnabledBooks() =
        runTest(UnconfinedTestDispatcher()) {
            repository.current.value = UserPreferences(disabledSources = setOf("PHB", "GONE"))
            val books =
                listOf(book("XPHB", Edition.Modern, SourceType.Core), book("PHB", Edition.Classic, SourceType.Core))
            val viewModel = SettingsViewModel(repository, FakeEntryRepository(books), FakeDataUpdates(), images)
            backgroundScope.launch { viewModel.uiState.collect {} }

            assertEquals(2, viewModel.uiState.value.totalBooks)
            assertEquals(1, viewModel.uiState.value.enabledBooks)
        }

    @Test
    fun dataUpdateSettingsAndCheckNowReachTheRepository() =
        runTest(UnconfinedTestDispatcher()) {
            val updates = FakeDataUpdates()
            val viewModel = SettingsViewModel(repository, FakeEntryRepository(), updates, images)
            backgroundScope.launch { viewModel.uiState.collect {} }

            viewModel.onAutomaticUpdatesChanged(false)
            viewModel.onWifiOnlyChanged(false)
            viewModel.onCheckNow()

            assertEquals(DataUpdateSettings(automatic = false, wifiOnly = false), viewModel.uiState.value.data.settings)
            assertEquals(1, updates.checks)
        }

    @Test
    fun pendingUpdateIsReadyToApply() =
        runTest(UnconfinedTestDispatcher()) {
            val updates = FakeDataUpdates()
            updates.current.value =
                DataUpdateState(lastOutcome = UpdateOutcome.Staged("v2"), pendingDataVersion = "v2")
            val viewModel = SettingsViewModel(repository, FakeEntryRepository(), updates, images)
            backgroundScope.launch { viewModel.uiState.collect {} }

            assertEquals(DataUpdateStatus.ReadyToApply("v2"), viewModel.uiState.value.dataStatus)
        }
}
