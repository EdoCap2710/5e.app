package io.github.edocap2710.fiveeapp.feature.search

import io.github.edocap2710.fiveeapp.core.data.prefs.RecentEntriesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.repository.SearchHits
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.EntryVersion
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.EntrySort
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption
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
    private val recent = FakeRecentEntries()

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(): SearchViewModel =
        SearchViewModel(repository, preferences, recent, debounceMillis = 300).also { runCurrent() }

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
    fun kindChipsRestrictTheResultsAndKeepEveryKindOffered() =
        runTest(dispatcher) {
            repository.hits = listOf(spell("Fireball"), condition("Prone"))
            val viewModel = viewModel()
            viewModel.onQueryChange("fire")
            advanceTimeBy(301)
            runCurrent()

            viewModel.onKindToggle(Kind.Condition)
            runCurrent()

            val results = viewModel.uiState.value.results as SearchResults.Found
            assertEquals(listOf(Kind.Condition), results.groups.map { it.kind })
            assertEquals(listOf(Kind.Spell, Kind.Condition), results.kinds)
            assertEquals(setOf(Kind.Condition), repository.kindQueries.last())

            viewModel.onKindToggle(Kind.Condition)
            runCurrent()

            assertEquals(2, (viewModel.uiState.value.results as SearchResults.Found).groups.size)
        }

    @Test
    fun aSearchOpenedFromAKindListStartsRestrictedToThatKind() =
        runTest(dispatcher) {
            repository.hits = listOf(spell("Fireball"), condition("Prone"))
            val viewModel =
                SearchViewModel(repository, preferences, recent, debounceMillis = 300, initialKind = Kind.Condition)
            runCurrent()
            assertEquals(setOf(Kind.Condition), viewModel.uiState.value.selectedKinds)

            viewModel.onQueryChange("fire")
            advanceTimeBy(301)
            runCurrent()

            val results = viewModel.uiState.value.results as SearchResults.Found
            assertEquals(listOf(Kind.Condition), results.groups.map { it.kind })
            assertEquals(setOf(Kind.Condition), repository.kindQueries.last())
        }

    @Test
    fun disabledBooksRepeatTheSearch() =
        runTest(dispatcher) {
            val viewModel = viewModel()
            viewModel.onQueryChange("fire")
            advanceTimeBy(301)
            runCurrent()

            preferences.updateDisabledSources { it + "XPHB" }
            runCurrent()

            assertEquals(2, repository.queries.size)
        }

    @Test
    fun hitsInTheTextStayApartFromThoseByName() =
        runTest(dispatcher) {
            repository.hits = listOf(spell("Fireball"))
            repository.textHits = listOf(spell("Antimagic Field"), condition("Burning"))
            val viewModel = viewModel()

            viewModel.onQueryChange("fire")
            advanceTimeBy(301)
            runCurrent()

            val results = viewModel.uiState.value.results as SearchResults.Found
            assertEquals(listOf("Fireball"), results.groups.flatMap { it.entries }.map { it.name })
            assertEquals(listOf(Kind.Spell, Kind.Condition), results.inText.map { it.kind })
            assertEquals(listOf(Kind.Spell, Kind.Condition), results.kinds)
        }

    @Test
    fun theLastPagesOpenedAreOfferedNewestFirst() =
        runTest(dispatcher) {
            repository.known = listOf(spell("Fireball"), condition("Prone"), spell("Wish"))
            listOf("spell:fireball|xphb", "spell:gone|xphb", "condition:prone|xphb", "spell:wish|xphb")
                .forEach { recent.opened(EntryId(it)) }
            val viewModel = viewModel()

            fun names() =
                viewModel.uiState.value.recent
                    .map { it.name }
            assertEquals(listOf("Wish", "Prone", "Fireball"), names())

            viewModel.onKindToggle(Kind.Spell)
            runCurrent()
            assertEquals(listOf("Wish", "Fireball"), names())

            viewModel.onClearRecent()
            runCurrent()
            assertEquals(emptyList<String>(), names())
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

    private class FakeRecentEntries : RecentEntriesRepository {
        override val recent = MutableStateFlow<List<EntryId>>(emptyList())

        override suspend fun opened(id: EntryId) {
            recent.value = listOf(id) + (recent.value - id)
        }

        override suspend fun clear() {
            recent.value = emptyList()
        }
    }

    private class FakePreferences : UserPreferencesRepository {
        override val preferences = MutableStateFlow(UserPreferences())

        override suspend fun setEdition(edition: Edition) {
            preferences.value = preferences.value.copy(edition = edition)
        }

        override suspend fun updateDisabledSources(transform: (Set<String>) -> Set<String>) {
            preferences.value = preferences.value.copy(disabledSources = transform(preferences.value.disabledSources))
        }
    }

    private class FakeEntryRepository : EntryRepository {
        var available = true
        var hits: List<EntrySummary> = emptyList()
        var textHits: List<EntrySummary> = emptyList()
        var known: List<EntrySummary> = emptyList()
        val queries = mutableListOf<Pair<String, Edition>>()
        val kindQueries = mutableListOf<Set<Kind>>()

        override suspend fun isContentAvailable(): Boolean = available

        override suspend fun search(
            query: String,
            visibility: ContentVisibility,
            kinds: Set<Kind>,
            limit: Int,
        ): SearchHits {
            queries += query to visibility.edition
            kindQueries += kinds
            if (!available) return SearchHits()

            fun List<EntrySummary>.ofKinds() = filter { kinds.isEmpty() || it.kind in kinds }
            return SearchHits(hits.ofKinds(), textHits.ofKinds())
        }

        override suspend fun getEntry(id: EntryId): Entry? = null

        override suspend fun resolveLink(
            id: EntryId,
            visibility: ContentVisibility,
        ): EntryId = id

        override suspend fun referencedBy(
            id: EntryId,
            visibility: ContentVisibility,
            limit: Int,
        ): List<EntrySummary> = emptyList()

        override suspend fun listByKind(
            kind: Kind,
            visibility: ContentVisibility,
            filter: EntryFilter,
            sort: EntrySort,
        ): List<EntrySummary> = emptyList()

        override suspend fun facetOptions(
            kind: Kind,
            keys: Set<String>,
            visibility: ContentVisibility,
            filter: EntryFilter,
        ): Map<String, List<FacetOption>> = emptyMap()

        override suspend fun countByKind(visibility: ContentVisibility): Map<Kind, Int> = emptyMap()

        override suspend fun sources(): List<SourceBook> = emptyList()

        override suspend fun versions(
            id: EntryId,
            visibility: ContentVisibility,
        ): List<EntryVersion> = emptyList()

        override suspend fun visibleAmong(
            ids: Collection<EntryId>,
            visibility: ContentVisibility,
        ): List<EntrySummary> = known.filter { it.id in ids && visibility.isEnabled(it.source) }

        override suspend fun levels(ids: Collection<EntryId>): Map<EntryId, Int> = emptyMap()

        override suspend fun subclassFeatureLevels(subclassIds: Collection<EntryId>): Map<EntryId, Set<Int>> =
            emptyMap()
    }
}
