package io.github.edocap2710.fiveeapp.feature.detail

import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryFlags
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Body
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.facets.Facets
import io.github.edocap2710.fiveeapp.core.model.header.Header
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DetailViewModelTest {
    private val fireball = EntryId("spell:fireball|xphb")
    private val blocks = listOf(Block.Paragraph(listOf(Inline.Text("Boom."))))
    private val repository = FakeEntryRepository()
    private val preferences = FakePreferences()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun loadsTheEntry() =
        runTest {
            repository.entry = entry(fireball)

            val state = DetailViewModel(fireball, repository, preferences).uiState.value

            assertEquals(fireball, state.entryId)
            assertEquals(
                DetailContent.Loaded(
                    name = "Fireball",
                    kind = Kind.Spell,
                    source = "XPHB",
                    page = 241,
                    edition = Edition.Modern,
                    header = Header.Empty,
                    blocks = blocks,
                ),
                state.content,
            )
        }

    @Test
    fun unknownIdIsNotFound() =
        runTest {
            val state = DetailViewModel(EntryId("spell:nope|xphb"), repository, preferences).uiState.value

            assertEquals(DetailContent.NotFound, state.content)
        }

    @Test
    fun linkClickNavigatesToTheResolvedEntryOnce() =
        runTest {
            repository.entry = entry(fireball)
            repository.resolved = EntryId("condition:prone|xphb")
            val viewModel = DetailViewModel(fireball, repository, preferences)

            viewModel.onLinkClick(EntryId("condition:prone|phb"))
            assertEquals(EntryId("condition:prone|xphb"), viewModel.uiState.value.pendingNavigation)
            assertEquals(listOf(EntryId("condition:prone|phb") to Edition.Modern), repository.resolveCalls)

            viewModel.onNavigationHandled()
            assertNull(viewModel.uiState.value.pendingNavigation)
        }

    @Test
    fun linksResolveWithTheCurrentEdition() =
        runTest {
            val viewModel = DetailViewModel(fireball, repository, preferences)
            preferences.preferences.value = UserPreferences(edition = Edition.Classic)

            viewModel.onLinkClick(EntryId("condition:prone|xphb"))

            assertEquals(Edition.Classic, repository.resolveCalls.single().second)
        }

    @Test
    fun referencedByFollowsTheEdition() =
        runTest {
            val viewModel = DetailViewModel(fireball, repository, preferences)
            assertEquals(
                listOf("Modern"),
                viewModel.uiState.value.referencedBy
                    .map { it.name },
            )

            preferences.preferences.value = UserPreferences(edition = Edition.Classic)

            assertEquals(
                listOf("Classic"),
                viewModel.uiState.value.referencedBy
                    .map { it.name },
            )
        }

    private fun entry(id: EntryId) =
        Entry(
            id = id,
            kind = Kind.Spell,
            name = "Fireball",
            source = "XPHB",
            page = 241,
            edition = Edition.Modern,
            parentId = null,
            subtitle = null,
            flags = EntryFlags(0),
            header = Header.Empty,
            facets = Facets(),
            body = Body(blocks = blocks),
        )

    private class FakePreferences : UserPreferencesRepository {
        override val preferences = MutableStateFlow(UserPreferences())

        override suspend fun setEdition(edition: Edition) {
            preferences.value = UserPreferences(edition = edition)
        }
    }

    private class FakeEntryRepository : EntryRepository {
        var entry: Entry? = null
        var resolved: EntryId? = null
        val resolveCalls = mutableListOf<Pair<EntryId, Edition>>()

        override suspend fun isContentAvailable(): Boolean = true

        override suspend fun search(
            query: String,
            edition: Edition,
            limit: Int,
        ): List<EntrySummary> = emptyList()

        override suspend fun getEntry(id: EntryId): Entry? = entry?.takeIf { it.id == id }

        override suspend fun resolveLink(
            id: EntryId,
            edition: Edition,
        ): EntryId {
            resolveCalls += id to edition
            return resolved ?: id
        }

        override suspend fun referencedBy(
            id: EntryId,
            edition: Edition,
            limit: Int,
        ): List<EntrySummary> = listOf(EntrySummary(EntryId("spell:x|phb"), Kind.Spell, edition.name, "PHB", null))

        override suspend fun listByKind(
            kind: Kind,
            edition: Edition,
            after: EntrySummary?,
            limit: Int,
        ): List<EntrySummary> = emptyList()

        override suspend fun countByKind(edition: Edition): Map<Kind, Int> = emptyMap()
    }
}
