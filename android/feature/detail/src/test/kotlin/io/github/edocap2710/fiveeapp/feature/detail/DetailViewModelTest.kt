package io.github.edocap2710.fiveeapp.feature.detail

import io.github.edocap2710.fiveeapp.core.data.image.ImageSettingsRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryFlags
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.EntryVersion
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Body
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.dice.Advantage
import io.github.edocap2710.fiveeapp.core.model.dice.DiceRoller
import io.github.edocap2710.fiveeapp.core.model.dice.DieRoller
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption
import io.github.edocap2710.fiveeapp.core.model.facets.Facets
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.model.image.ImageAccess
import io.github.edocap2710.fiveeapp.core.model.image.ImageLoading
import io.github.edocap2710.fiveeapp.core.model.image.ImageSettings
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DetailViewModelTest {
    private val fireball = EntryId("spell:fireball|xphb")
    private val blocks = listOf(Block.Paragraph(listOf(Inline.Text("Boom."))))
    private val lore = listOf(Block.Paragraph(listOf(Inline.Text("Wizards love it."))))
    private val picture = Block.Image("spells/XPHB/Fireball.webp", width = 800, height = 600)
    private val repository = FakeEntryRepository()
    private val preferences = FakePreferences()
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
    fun loadsTheEntry() =
        runTest {
            repository.entry = entry(fireball)

            val state = DetailViewModel(fireball, repository, preferences, images).uiState.value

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
    fun loadedContentCarriesTheLoreAndItsImages() =
        runTest {
            repository.entry =
                entry(fireball).copy(body = Body(blocks = blocks, fluff = lore, images = listOf(picture)))

            val content = DetailViewModel(fireball, repository, preferences, images).uiState.value.content

            assertEquals(lore, (content as DetailContent.Loaded).fluff)
            assertEquals(listOf(picture), content.images)
        }

    @Test
    fun imageSettingsFollowTheRepository() =
        runTest {
            repository.entry = entry(fireball)
            val viewModel = DetailViewModel(fireball, repository, preferences, images)
            assertEquals(ImageSettings.Disabled, viewModel.uiState.value.images)

            val settings = ImageSettings("https://example.org/img/", ImageAccess.CacheOnly)
            images.settings.value = settings

            assertEquals(settings, viewModel.uiState.value.images)
        }

    @Test
    fun previewPagesLeaveOutTheLore() =
        runTest {
            val prone = EntryId("condition:prone|phb")
            repository.entry = entry(fireball)
            repository.entries[prone] =
                entry(prone, name = "Prone").copy(body = Body(blocks = blocks, fluff = lore, images = listOf(picture)))
            val viewModel = DetailViewModel(fireball, repository, preferences, images)

            viewModel.onLinkClick(prone)

            val content = requireNotNull(viewModel.uiState.value.preview).current.content as DetailContent.Loaded
            assertEquals(emptyList<Block>(), content.fluff)
            assertEquals(emptyList<Block.Image>(), content.images)
        }

    @Test
    fun unknownIdIsNotFound() =
        runTest {
            val state = DetailViewModel(EntryId("spell:nope|xphb"), repository, preferences, images).uiState.value

            assertEquals(DetailContent.NotFound, state.content)
        }

    @Test
    fun linkClickOpensThePreviewOfTheResolvedEntryWithoutNavigating() =
        runTest {
            val prone = EntryId("condition:prone|xphb")
            repository.entries[fireball] = entry(fireball)
            repository.entries[prone] = entry(prone, name = "Prone")
            repository.resolved = prone
            val viewModel = DetailViewModel(fireball, repository, preferences, images)

            viewModel.onLinkClick(EntryId("condition:prone|phb"))

            val preview = requireNotNull(viewModel.uiState.value.preview)
            assertEquals(listOf(prone), preview.pages.map { it.entryId })
            assertEquals("Prone", (preview.current.content as DetailContent.Loaded).name)
            assertEquals(listOf(EntryId("condition:prone|phb") to Edition.Modern), repository.resolveCalls)
            assertNull(viewModel.uiState.value.pendingNavigation)
        }

    @Test
    fun previewOfADisabledBookSaysSoButStillOpens() =
        runTest {
            val prone = EntryId("condition:prone|xphb")
            repository.entries[prone] = entry(prone, name = "Prone")
            preferences.preferences.value = UserPreferences(disabledSources = setOf("XPHB"))
            val viewModel = DetailViewModel(fireball, repository, preferences, images)

            viewModel.onLinkClick(prone)
            val page = requireNotNull(viewModel.uiState.value.preview).current
            viewModel.onPreviewOpen()

            assertTrue(page.sourceDisabled)
            assertEquals(prone, viewModel.uiState.value.pendingNavigation)
        }

    @Test
    fun linksResolveWithTheCurrentEdition() =
        runTest {
            val viewModel = DetailViewModel(fireball, repository, preferences, images)
            preferences.preferences.value = UserPreferences(edition = Edition.Classic)

            viewModel.onLinkClick(EntryId("condition:prone|xphb"))

            assertEquals(Edition.Classic, repository.resolveCalls.single().second)
        }

    @Test
    fun linkToAMissingEntryPreviewsNotFound() =
        runTest {
            val viewModel = DetailViewModel(fireball, repository, preferences, images)

            viewModel.onLinkClick(EntryId("condition:nope|xphb"))

            assertEquals(
                DetailContent.NotFound,
                viewModel.uiState.value.preview
                    ?.current
                    ?.content,
            )
        }

    @Test
    fun linkInsideThePreviewOpensInTheSameSheetAndBackReturns() =
        runTest {
            val prone = EntryId("condition:prone|xphb")
            val grappled = EntryId("condition:grappled|xphb")
            repository.entries[prone] = entry(prone, name = "Prone")
            repository.entries[grappled] = entry(grappled, name = "Grappled")
            val viewModel = DetailViewModel(fireball, repository, preferences, images)

            viewModel.onLinkClick(prone)
            viewModel.onLinkClick(grappled)
            assertEquals(
                listOf(prone, grappled),
                viewModel.uiState.value.preview
                    ?.pages
                    ?.map { it.entryId },
            )
            assertEquals(
                true,
                viewModel.uiState.value.preview
                    ?.canGoBack,
            )

            viewModel.onPreviewBack()
            assertEquals(
                listOf(prone),
                viewModel.uiState.value.preview
                    ?.pages
                    ?.map { it.entryId },
            )

            viewModel.onPreviewBack()
            assertEquals(
                listOf(prone),
                viewModel.uiState.value.preview
                    ?.pages
                    ?.map { it.entryId },
            )
        }

    @Test
    fun openNavigatesToThePreviewedEntryOnceAndClosesTheSheet() =
        runTest {
            val prone = EntryId("condition:prone|xphb")
            repository.entries[prone] = entry(prone, name = "Prone")
            val viewModel = DetailViewModel(fireball, repository, preferences, images)
            viewModel.onLinkClick(prone)

            viewModel.onPreviewOpen()

            assertEquals(prone, viewModel.uiState.value.pendingNavigation)
            assertNull(viewModel.uiState.value.preview)

            viewModel.onNavigationHandled()
            assertNull(viewModel.uiState.value.pendingNavigation)
        }

    @Test
    fun dismissClosesThePreviewWithoutNavigating() =
        runTest {
            val viewModel = DetailViewModel(fireball, repository, preferences, images)
            viewModel.onLinkClick(EntryId("condition:prone|xphb"))

            viewModel.onPreviewDismiss()

            assertNull(viewModel.uiState.value.preview)
            assertNull(viewModel.uiState.value.pendingNavigation)
        }

    @Test
    fun previewShowsOnlyTheStartOfALongBody() =
        runTest {
            val long = EntryId("class:fighter|xphb")
            val paragraphs = List(40) { Block.Paragraph(listOf(Inline.Text("Paragraph $it ".repeat(20)))) }
            repository.entries[long] = entry(long, name = "Fighter", blocks = paragraphs)
            val viewModel = DetailViewModel(fireball, repository, preferences, images)

            viewModel.onLinkClick(long)

            val page = requireNotNull(viewModel.uiState.value.preview).current
            assertTrue(page.truncated)
            assertTrue((page.content as DetailContent.Loaded).blocks.size < paragraphs.size)
        }

    @Test
    fun diceSpanClickRollsAndShowsTheOutcome() =
        runTest {
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, DiceRoller(ScriptedDieRoller(3, 4)))

            viewModel.onDiceSpanClick(diceSpan("2d6"))

            assertEquals(
                7,
                viewModel.uiState.value.dice
                    ?.result
                    ?.total,
            )
        }

    @Test
    fun rerollRollsAgain() =
        runTest {
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, DiceRoller(ScriptedDieRoller(3, 4, 6, 6)))
            viewModel.onDiceSpanClick(diceSpan("2d6"))

            viewModel.onDiceReroll()

            assertEquals(
                12,
                viewModel.uiState.value.dice
                    ?.result
                    ?.total,
            )
        }

    @Test
    fun advantageRerollsTheSameSpanWithTwoD20() =
        runTest {
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, DiceRoller(ScriptedDieRoller(10, 5, 17)))
            viewModel.onDiceSpanClick(diceSpan("1d20+5", mode = "d20"))
            assertEquals(
                15,
                viewModel.uiState.value.dice
                    ?.result
                    ?.total,
            )

            viewModel.onDiceAdvantage(Advantage.Advantage)

            val dice = requireNotNull(viewModel.uiState.value.dice)
            assertEquals(22, dice.result.total)
            assertEquals(Advantage.Advantage, dice.request.advantage)
        }

    @Test
    fun spanWithoutExpressionDoesNotRoll() =
        runTest {
            val viewModel = DetailViewModel(fireball, repository, preferences, images)

            viewModel.onDiceSpanClick(diceSpan(null))

            assertNull(viewModel.uiState.value.dice)
        }

    @Test
    fun dismissingTheRollClearsIt() =
        runTest {
            val viewModel = DetailViewModel(fireball, repository, preferences, images, DiceRoller(ScriptedDieRoller(1)))
            viewModel.onDiceSpanClick(diceSpan("1d4"))

            viewModel.onDiceDismiss()

            assertNull(viewModel.uiState.value.dice)
        }

    private fun diceSpan(
        expression: String?,
        mode: String? = null,
    ) = Inline.Dice(content = listOf(Inline.Text(expression.orEmpty())), expression = expression, mode = mode)

    private class ScriptedDieRoller(
        vararg values: Int,
    ) : DieRoller {
        private val queue = ArrayDeque(values.toList())

        override fun roll(faces: Int): Int = queue.removeFirst()
    }

    @Test
    fun referencedByFollowsTheEdition() =
        runTest {
            val viewModel = DetailViewModel(fireball, repository, preferences, images)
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

    private fun entry(
        id: EntryId,
        name: String = "Fireball",
        blocks: List<Block> = this.blocks,
    ) = Entry(
        id = id,
        kind = Kind.Spell,
        name = name,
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

    private class FakeImageSettings : ImageSettingsRepository {
        override val loading = MutableStateFlow(ImageLoading.WifiOnly)
        override val settings = MutableStateFlow(ImageSettings.Disabled)

        override suspend fun setLoading(loading: ImageLoading) {
            this.loading.value = loading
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
        var entry: Entry? = null
        val entries = mutableMapOf<EntryId, Entry>()
        var resolved: EntryId? = null
        val resolveCalls = mutableListOf<Pair<EntryId, Edition>>()

        override suspend fun isContentAvailable(): Boolean = true

        override suspend fun search(
            query: String,
            visibility: ContentVisibility,
            kinds: Set<Kind>,
            limit: Int,
        ): List<EntrySummary> = emptyList()

        override suspend fun getEntry(id: EntryId): Entry? = entries[id] ?: entry?.takeIf { it.id == id }

        override suspend fun resolveLink(
            id: EntryId,
            visibility: ContentVisibility,
        ): EntryId {
            resolveCalls += id to visibility.edition
            return resolved ?: id
        }

        override suspend fun referencedBy(
            id: EntryId,
            visibility: ContentVisibility,
            limit: Int,
        ): List<EntrySummary> =
            listOf(EntrySummary(EntryId("spell:x|phb"), Kind.Spell, visibility.edition.name, "PHB", null))

        override suspend fun listByKind(
            kind: Kind,
            visibility: ContentVisibility,
            filter: EntryFilter,
            after: EntrySummary?,
            limit: Int,
        ): List<EntrySummary> = emptyList()

        override suspend fun countMatching(
            kind: Kind,
            visibility: ContentVisibility,
            filter: EntryFilter,
        ): Int = 0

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
        ): List<EntrySummary> = emptyList()

        override suspend fun levels(ids: Collection<EntryId>): Map<EntryId, Int> = emptyMap()

        override suspend fun subclassFeatureLevels(subclassIds: Collection<EntryId>): Map<EntryId, Set<Int>> =
            emptyMap()
    }
}
