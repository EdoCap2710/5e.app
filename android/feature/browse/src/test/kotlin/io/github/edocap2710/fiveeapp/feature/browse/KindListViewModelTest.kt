package io.github.edocap2710.fiveeapp.feature.browse

import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferences
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Kind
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
    private val modern = (1..5).map { spell("Spell $it") }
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

    private fun viewModel() = KindListViewModel(Kind.Spell, repository, preferences, pageSize = 2)

    @Test
    fun loadsTheFirstPage() =
        runTest {
            val state = viewModel().uiState.value

            assertEquals(modern.take(2), state.entries)
            assertFalse(state.isLoading)
            assertFalse(state.endReached)
        }

    @Test
    fun loadMoreAppendsPagesUntilTheEnd() =
        runTest {
            val viewModel = viewModel()

            viewModel.onLoadMore()
            viewModel.onLoadMore()

            assertEquals(modern, viewModel.uiState.value.entries)
            assertTrue(viewModel.uiState.value.endReached)
            assertEquals(listOf(null, modern[1].id, modern[3].id), repository.pageRequests.map { it.second })
        }

    @Test
    fun loadMoreAfterTheEndDoesNothing() =
        runTest {
            val viewModel = viewModel()
            viewModel.onLoadMore()
            viewModel.onLoadMore()

            viewModel.onLoadMore()

            assertEquals(3, repository.pageRequests.size)
        }

    @Test
    fun editionChangeRestartsTheList() =
        runTest {
            val viewModel = viewModel()
            viewModel.onLoadMore()

            preferences.preferences.value = UserPreferences(edition = Edition.Classic)

            assertEquals(classic, viewModel.uiState.value.entries)
            assertTrue(viewModel.uiState.value.endReached)
        }
}
