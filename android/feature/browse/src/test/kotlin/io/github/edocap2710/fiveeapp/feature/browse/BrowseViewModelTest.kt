package io.github.edocap2710.fiveeapp.feature.browse

import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferences
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.HomeGroup
import io.github.edocap2710.fiveeapp.core.model.Kind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun groupsOnlyKindsWithEntries() {
        val groups = BrowseViewModel.homeGroups(mapOf(Kind.Spell to 3, Kind.Condition to 2, Kind.Monster to 0))

        assertEquals(
            listOf(
                BrowseGroup(HomeGroup.Character, listOf(BrowseKind(Kind.Spell, 3))),
                BrowseGroup(HomeGroup.Rules, listOf(BrowseKind(Kind.Condition, 2))),
            ),
            groups,
        )
    }

    @Test
    fun itemsAppearInBothTheCharacterAndGameMasterGroups() {
        val withItems = BrowseViewModel.homeGroups(mapOf(Kind.Item to 1)).map { it.group }

        assertEquals(listOf(HomeGroup.Character, HomeGroup.GameMaster), withItems)
    }

    @Test
    fun unlistedKindsAreHidden() {
        val groups = BrowseViewModel.homeGroups(mapOf(Kind.Unknown to 4, Kind.ClassFeature to 9))

        assertEquals(emptyList<BrowseGroup>(), groups)
    }

    @Test
    fun countsFollowTheEditionSetting() =
        runTest {
            val preferences = FakePreferences()
            val repository =
                FakeEntryRepository(
                    counts = mapOf(Edition.Modern to mapOf(Kind.Spell to 2), Edition.Classic to mapOf(Kind.Spell to 5)),
                )
            val viewModel = BrowseViewModel(repository, preferences)
            assertEquals(
                BrowseUiState.Groups(listOf(BrowseGroup(HomeGroup.Character, listOf(BrowseKind(Kind.Spell, 2))))),
                viewModel.uiState.value,
            )

            preferences.preferences.value = UserPreferences(edition = Edition.Classic)

            assertEquals(
                BrowseUiState.Groups(listOf(BrowseGroup(HomeGroup.Character, listOf(BrowseKind(Kind.Spell, 5))))),
                viewModel.uiState.value,
            )
        }

    @Test
    fun missingDatabaseShowsContentUnavailable() =
        runTest {
            val viewModel = BrowseViewModel(FakeEntryRepository(available = false), FakePreferences())

            assertEquals(BrowseUiState.ContentUnavailable, viewModel.uiState.value)
        }
}
