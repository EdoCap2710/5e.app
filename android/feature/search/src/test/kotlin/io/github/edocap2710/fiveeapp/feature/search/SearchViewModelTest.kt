package io.github.edocap2710.fiveeapp.feature.search

import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SearchViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val repository = FakeEntryRepository()
    private val preferences = FakePreferences()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(): SearchViewModel =
        SearchViewModel(repository, preferences, debounceMillis = 300).also { runCurrent() }

    @Test
    fun startsIdleWithAnEmptyQuery() =
        runTest(dispatcher) {
            assertEquals(SearchUiState(), viewModel().uiState.value)
        }

    @Test
    fun queryIsShownImmediatelyAndSearchedAfterTheDebounce() =
        runTest(dispatcher) {
            repository.hits = listOf(spell("Fireball"))
            val viewModel = viewModel()

            viewModel.onQueryChange("fire")
            runCurrent()
            assertEquals("fire", viewModel.uiState.value.query)
            assertEquals(SearchResults.Idle, viewModel.uiState.value.results)

            advanceTimeBy(301)
            runCurrent()
            assertEquals(listOf("fire" to Edition.Modern), repository.queries)
            assertEquals(
                SearchResults.Found(listOf(SearchResultGroup(Kind.Spell, listOf(spell("Fireball"))))),
                viewModel.uiState.value.results,
            )
        }

    @Test
    fun fastTypingSearchesOnlyTheSettledQuery() =
        runTest(dispatcher) {
            val viewModel = viewModel()

            viewModel.onQueryChange("f")
            advanceTimeBy(100)
            viewModel.onQueryChange("fi")
            advanceTimeBy(100)
            viewModel.onQueryChange("fire")
            advanceTimeBy(301)
            runCurrent()

            assertEquals(listOf("fire" to Edition.Modern), repository.queries)
        }

    @Test
    fun clearingTheQueryGoesBackToIdleWithoutSearching() =
        runTest(dispatcher) {
            repository.hits = listOf(spell("Fireball"))
            val viewModel = viewModel()
            viewModel.onQueryChange("fire")
            advanceTimeBy(301)
            runCurrent()

            viewModel.onQueryChange("  ")
            runCurrent()

            assertEquals(SearchResults.Idle, viewModel.uiState.value.results)
            assertEquals(1, repository.queries.size)
        }

    @Test
    fun noHitsShowsNoResults() =
        runTest(dispatcher) {
            val viewModel = viewModel()

            viewModel.onQueryChange("zzz ")
            advanceTimeBy(301)
            runCurrent()

            assertEquals(SearchResults.NoResults("zzz"), viewModel.uiState.value.results)
        }

    @Test
    fun missingDatabaseShowsContentUnavailable() =
        runTest(dispatcher) {
            repository.available = false
            val viewModel = viewModel()

            viewModel.onQueryChange("fire")
            advanceTimeBy(301)
            runCurrent()

            assertEquals(SearchResults.ContentUnavailable, viewModel.uiState.value.results)
        }

    @Test
    fun editionChangeRepeatsTheSearch() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            viewModel.onQueryChange("fire")
            advanceTimeBy(301)
            runCurrent()

            preferences.preferences.value = UserPreferences(edition = Edition.Classic)
            runCurrent()

            assertEquals(listOf("fire" to Edition.Modern, "fire" to Edition.Classic), repository.queries)
        }

    @Test
    fun groupsFollowTheRankOfTheirBestHit() {
        val hits = listOf(spell("Fireball"), condition("Prone"), spell("Fire Bolt"))

        val groups = SearchViewModel.groupByKind(hits)

        assertEquals(listOf(Kind.Spell, Kind.Condition), groups.map { it.kind })
        assertEquals(listOf("Fireball", "Fire Bolt"), groups.first().entries.map { it.name })
    }

    private fun spell(name: String) =
        EntrySummary(EntryId("spell:${name.lowercase()}|xphb"), Kind.Spell, name, "XPHB", null)

    private fun condition(name: String) =
        EntrySummary(EntryId("condition:${name.lowercase()}|xphb"), Kind.Condition, name, "XPHB", null)

    private class FakePreferences : UserPreferencesRepository {
        override val preferences = MutableStateFlow(UserPreferences())

        override suspend fun setEdition(edition: Edition) {
            preferences.value = UserPreferences(edition = edition)
        }
    }

    private class FakeEntryRepository : EntryRepository {
        var available = true
        var hits: List<EntrySummary> = emptyList()
        val queries = mutableListOf<Pair<String, Edition>>()

        override suspend fun isContentAvailable(): Boolean = available

        override suspend fun search(
            query: String,
            edition: Edition,
            limit: Int,
        ): List<EntrySummary> {
            queries += query to edition
            return if (available) hits else emptyList()
        }

        override suspend fun getEntry(id: EntryId): Entry? = null

        override suspend fun resolveLink(
            id: EntryId,
            edition: Edition,
        ): EntryId = id

        override suspend fun referencedBy(
            id: EntryId,
            edition: Edition,
            limit: Int,
        ): List<EntrySummary> = emptyList()

        override suspend fun listByKind(
            kind: Kind,
            edition: Edition,
            after: EntrySummary?,
            limit: Int,
        ): List<EntrySummary> = emptyList()

        override suspend fun countByKind(edition: Edition): Map<Kind, Int> = emptyMap()
    }
}
