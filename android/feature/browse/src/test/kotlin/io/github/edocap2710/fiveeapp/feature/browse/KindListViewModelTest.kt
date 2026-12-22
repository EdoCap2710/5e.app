package io.github.edocap2710.fiveeapp.feature.browse

import androidx.lifecycle.SavedStateHandle
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferences
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.EntrySort
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption
import io.github.edocap2710.fiveeapp.core.model.facets.NumRange
import io.github.edocap2710.fiveeapp.core.model.facets.SortKey
import io.github.edocap2710.fiveeapp.core.ui.filter.FacetCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class KindListViewModelTest {
    private val modern = (1..5).map { spell("Spell $it", level = it) }
    private val classic = listOf(spell("Fireball", "PHB"))
    private val preferences = FakePreferences()
    private val repository = FakeEntryRepository(entries = mapOf(Edition.Modern to modern, Edition.Classic to classic))

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private val savedState = SavedStateHandle()

    private fun viewModel(handle: SavedStateHandle = savedState) =
        KindListViewModel(Kind.Spell, handle, repository, preferences)

    @Test
    fun loadsEveryEntry() =
        runTest {
            val state = viewModel().uiState.value

            assertEquals(modern, state.entries)
            assertEquals(5, state.matchCount)
            assertFalse(state.isLoading)
        }

    @Test
    fun anotherOrderReloadsTheListAndSurvivesInTheSavedState() =
        runTest {
            val byLevel = EntrySort(SortKey.Level, descending = true)
            val viewModel = viewModel()

            viewModel.onSort(byLevel)

            assertEquals(modern.reversed(), viewModel.uiState.value.entries)
            assertEquals(byLevel, viewModel.uiState.value.sort)
            assertEquals(byLevel, viewModel().uiState.value.sort)
            assertEquals(listOf(EntrySort.ByName, byLevel, byLevel), repository.sorts)
        }

    @Test
    fun aSelectedValueThatNoRowHasAnyMoreStaysToBeTakenBack() =
        runTest {
            repository.options =
                mapOf("classes" to listOf(FacetOption("mage", null, 3), FacetOption("wizard", null, 9)))
            val viewModel = viewModel()
            viewModel.onToggleValue("classes", "mage")

            repository.options = mapOf("classes" to listOf(FacetOption("wizard", null, 9)))
            preferences.updateDisabledSources { it + "WoW" }

            fun counts() =
                viewModel.uiState.value.facets
                    .first { it.spec.key == "classes" }
                    .options
                    .associate { it.value to it.count }
            assertEquals(mapOf("mage" to 0, "wizard" to 9), counts())

            viewModel.onToggleValue("classes", "mage")
            assertEquals(mapOf("wizard" to 9), counts())
        }

    @Test
    fun editionChangeRestartsTheList() =
        runTest {
            val viewModel = viewModel()

            preferences.preferences.value = UserPreferences(edition = Edition.Classic)

            assertEquals(classic, viewModel.uiState.value.entries)
        }

    @Test
    fun disablingABookRestartsTheListWithoutIt() =
        runTest {
            val viewModel = viewModel()

            preferences.updateDisabledSources { it + "XPHB" }

            assertTrue(
                viewModel.uiState.value.entries
                    .isEmpty(),
            )
        }

    @Test
    fun togglingAValueFiltersTheListAndCountsTheMatches() =
        runTest {
            val wizard = EntryFilter(values = mapOf("classes" to setOf("wizard")))
            repository.matching = mapOf(wizard to setOf(modern[2].id))
            val viewModel = viewModel()

            viewModel.onToggleValue("classes", "wizard")

            val state = viewModel.uiState.value
            assertEquals(listOf(modern[2]), state.entries)
            assertEquals(wizard, state.filter)
            assertEquals(1, state.matchCount)
            assertEquals(1, state.activeFilterCount)
            assertEquals(wizard, repository.filters.last())
        }

    @Test
    fun rangesAndClearingUpdateTheFilter() =
        runTest {
            val viewModel = viewModel()

            viewModel.onRangeChange("level", NumRange(3.0, 3.0))
            viewModel.onToggleValue("ritual", "true")
            assertEquals(2, viewModel.uiState.value.activeFilterCount)

            viewModel.onClearFacet("level")
            assertEquals(setOf("ritual"), viewModel.uiState.value.filter.activeKeys)

            viewModel.onClearAll()
            assertTrue(viewModel.uiState.value.filter.isEmpty)
            assertEquals(modern, viewModel.uiState.value.entries)
        }

    @Test
    fun theFilterSurvivesInTheSavedState() =
        runTest {
            viewModel().onRangeChange("level", NumRange(3.0, 3.0))

            val restored =
                viewModel(
                    SavedStateHandle(
                        mapOf(KindListViewModel.FILTER_KEY to savedState.get<String>(KindListViewModel.FILTER_KEY)),
                    ),
                )

            assertEquals(mapOf("level" to NumRange(3.0, 3.0)), restored.uiState.value.filter.ranges)
        }

    @Test
    fun facetsComeFromTheCatalogWithTheirOptionsInDisplayOrder() =
        runTest {
            repository.options =
                mapOf(
                    "school" to listOf(FacetOption("necromancy", null, 1), FacetOption("evocation", null, 3)),
                    "ritual" to listOf(FacetOption("true", 1.0, 2), FacetOption("false", 0.0, 9)),
                )

            val state = viewModel().uiState.value

            assertEquals(FacetCatalog.forKind(Kind.Spell).map { it.key }, state.facets.map { it.spec.key })
            assertEquals(
                listOf("evocation", "necromancy"),
                state.facets
                    .first { it.spec.key == "school" }
                    .options
                    .map { it.value },
            )
            assertEquals(
                listOf("true"),
                state.facets
                    .first { it.spec.key == "ritual" }
                    .options
                    .map { it.value },
            )
            // Quick chips only for facets that have values.
            assertEquals(listOf("school", "ritual"), state.quickFacets.map { it.spec.key })
            assertEquals(FacetCatalog.forKind(Kind.Spell).map { it.key }.toSet(), repository.facetRequests.last())
        }
}
