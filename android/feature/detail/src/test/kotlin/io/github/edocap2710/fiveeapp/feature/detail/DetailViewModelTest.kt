package io.github.edocap2710.fiveeapp.feature.detail

import androidx.lifecycle.SavedStateHandle
import io.github.edocap2710.fiveeapp.core.data.image.ImageSettingsRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.RecentEntriesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.SubclassChoice
import io.github.edocap2710.fiveeapp.core.data.prefs.SubclassChoiceRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.repository.SearchHits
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
import io.github.edocap2710.fiveeapp.core.model.facets.EntrySort
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption
import io.github.edocap2710.fiveeapp.core.model.facets.Facets
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.model.image.ImageAccess
import io.github.edocap2710.fiveeapp.core.model.image.ImageLoading
import io.github.edocap2710.fiveeapp.core.model.image.ImageSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
    private val choices = FakeSubclassChoices()
    private val recent = FakeRecentEntries()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun anOpenedPageIsRememberedButNotAMissingOneOrAPreview() =
        runTest {
            val prone = EntryId("condition:prone|xphb")
            repository.entries[fireball] = entry(fireball)
            repository.entries[prone] = entry(prone)

            DetailViewModel(fireball, repository, preferences, images, choices, recent, SavedStateHandle())
                .onLinkClick(prone)
            val gone = EntryId("spell:gone|phb")
            DetailViewModel(gone, repository, preferences, images, choices, recent, SavedStateHandle())

            assertEquals(listOf(fireball), recent.recent.value)
        }

    @Test
    fun loadsTheEntry() =
        runTest {
            repository.entry = entry(fireball)

            val state =
                DetailViewModel(
                    fireball,
                    repository,
                    preferences,
                    images,
                    choices,
                    recent,
                    SavedStateHandle(),
                ).uiState.value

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

            val content =
                DetailViewModel(
                    fireball,
                    repository,
                    preferences,
                    images,
                    choices,
                    recent,
                    SavedStateHandle(),
                ).uiState.value.content

            assertEquals(lore, (content as DetailContent.Loaded).fluff)
            assertEquals(listOf(picture), content.images)
        }

    @Test
    fun imageSettingsFollowTheRepository() =
        runTest {
            repository.entry = entry(fireball)
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, choices, recent, SavedStateHandle())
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
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, choices, recent, SavedStateHandle())

            viewModel.onLinkClick(prone)

            val content = requireNotNull(viewModel.uiState.value.preview).current.content as DetailContent.Loaded
            assertEquals(emptyList<Block>(), content.fluff)
            assertEquals(emptyList<Block.Image>(), content.images)
        }

    @Test
    fun unknownIdIsNotFound() =
        runTest {
            val state =
                DetailViewModel(
                    EntryId("spell:nope|xphb"),
                    repository,
                    preferences,
                    images,
                    choices,
                    recent,
                    SavedStateHandle(),
                ).uiState.value

            assertEquals(DetailContent.NotFound, state.content)
        }

    @Test
    fun linkClickOpensThePreviewOfTheResolvedEntryWithoutNavigating() =
        runTest {
            val prone = EntryId("condition:prone|xphb")
            repository.entries[fireball] = entry(fireball)
            repository.entries[prone] = entry(prone, name = "Prone")
            repository.resolved = prone
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, choices, recent, SavedStateHandle())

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
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, choices, recent, SavedStateHandle())

            viewModel.onLinkClick(prone)
            val page = requireNotNull(viewModel.uiState.value.preview).current
            viewModel.onPreviewOpen()

            assertTrue(page.sourceDisabled)
            assertEquals(prone, viewModel.uiState.value.pendingNavigation)
        }

    @Test
    fun linksResolveWithTheCurrentEdition() =
        runTest {
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, choices, recent, SavedStateHandle())
            preferences.preferences.value = UserPreferences(edition = Edition.Classic)

            viewModel.onLinkClick(EntryId("condition:prone|xphb"))

            assertEquals(Edition.Classic, repository.resolveCalls.single().second)
        }

    @Test
    fun linkToAMissingEntryPreviewsNotFound() =
        runTest {
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, choices, recent, SavedStateHandle())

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
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, choices, recent, SavedStateHandle())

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
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, choices, recent, SavedStateHandle())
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
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, choices, recent, SavedStateHandle())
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
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, choices, recent, SavedStateHandle())

            viewModel.onLinkClick(long)

            val page = requireNotNull(viewModel.uiState.value.preview).current
            assertTrue(page.truncated)
            assertTrue((page.content as DetailContent.Loaded).blocks.size < paragraphs.size)
        }

    @Test
    fun diceSpanClickRollsAndShowsTheOutcome() =
        runTest {
            val viewModel =
                DetailViewModel(
                    fireball,
                    repository,
                    preferences,
                    images,
                    choices,
                    recent,
                    SavedStateHandle(),
                    diceRoller = DiceRoller(ScriptedDieRoller(3, 4)),
                )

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
                DetailViewModel(
                    fireball,
                    repository,
                    preferences,
                    images,
                    choices,
                    recent,
                    SavedStateHandle(),
                    diceRoller = DiceRoller(ScriptedDieRoller(3, 4, 6, 6)),
                )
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
                DetailViewModel(
                    fireball,
                    repository,
                    preferences,
                    images,
                    choices,
                    recent,
                    SavedStateHandle(),
                    diceRoller = DiceRoller(ScriptedDieRoller(10, 5, 17)),
                )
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
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, choices, recent, SavedStateHandle())

            viewModel.onDiceSpanClick(diceSpan(null))

            assertNull(viewModel.uiState.value.dice)
        }

    @Test
    fun dismissingTheRollClearsIt() =
        runTest {
            val viewModel =
                DetailViewModel(
                    fireball,
                    repository,
                    preferences,
                    images,
                    choices,
                    recent,
                    SavedStateHandle(),
                    diceRoller = DiceRoller(ScriptedDieRoller(1)),
                )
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
            val viewModel =
                DetailViewModel(fireball, repository, preferences, images, choices, recent, SavedStateHandle())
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

    @Test
    fun theVersionsOfTheRowAreOffered() =
        runTest {
            val wow = EntryId("spell:fireball|wow")
            repository.entry = entry(fireball)
            repository.versions =
                listOf(EntryVersion(fireball, "XPHB", Edition.Modern), EntryVersion(wow, "WoW", Edition.Modern))

            val state =
                DetailViewModel(
                    fireball,
                    repository,
                    preferences,
                    images,
                    choices,
                    recent,
                    SavedStateHandle(),
                ).uiState.value

            assertEquals(listOf(fireball, wow), state.versions.map { it.id })
            assertEquals(fireball, state.shownId)
        }

    @Test
    fun pickingAVersionShowsItInPlace() =
        runTest {
            val wow = EntryId("spell:fireball|wow")
            repository.entries[fireball] = entry(fireball)
            repository.entries[wow] = entry(wow).copy(source = "WoW")
            val handle = SavedStateHandle()
            val viewModel = DetailViewModel(fireball, repository, preferences, images, choices, recent, handle)

            viewModel.onVersionSelected(wow)

            val state = viewModel.uiState.value
            assertEquals(fireball, state.entryId)
            assertEquals(wow, state.shownId)
            assertEquals("WoW", (state.content as DetailContent.Loaded).source)
            assertEquals(wow, repository.versionCalls.last())
            val restored =
                DetailViewModel(
                    fireball,
                    repository,
                    preferences,
                    images,
                    choices,
                    recent,
                    handle,
                ).uiState.value
            assertEquals("the picked version survives process death", wow, restored.shownId)
        }

    @Test
    fun aClassWithoutAChosenSubclassPromptsAtItsSubclassLevels() =
        runTest {
            val paladin = givenPaladin()

            val page =
                requireNotNull(
                    DetailViewModel(
                        paladin,
                        repository,
                        preferences,
                        images,
                        choices,
                        recent,
                        SavedStateHandle(),
                    ).uiState.value.classPage,
                )

            assertEquals(listOf(3, 7), page.items.filterIsInstance<ClassPageItem.ChooseSubclass>().map { it.level })
            assertEquals(listOf("Oath of Devotion", "Oath of Glory"), page.subclasses.map { it.name })
            assertNull(page.chosen)
        }

    @Test
    fun choosingASubclassInlinesItsFeaturesAndIsRememberedForTheClass() =
        runTest {
            val paladin = givenPaladin()
            val viewModel =
                DetailViewModel(paladin, repository, preferences, images, choices, recent, SavedStateHandle())
            viewModel.onOpenSubclassPicker()
            assertTrue(viewModel.uiState.value.subclassPickerVisible)

            viewModel.onSubclassSelected(
                viewModel.uiState.value.classPage!!
                    .subclasses
                    .first(),
            )

            val state = viewModel.uiState.value
            assertFalse(state.subclassPickerVisible)
            val page = requireNotNull(state.classPage)
            assertEquals(ChosenSubclass("Oath of Devotion", ClassPageSamples.devotion, "XPHB"), page.chosen)
            assertEquals(
                listOf(3, 7),
                page.items.filterIsInstance<ClassPageItem.SubclassFeatures>().map { it.level },
            )
            assertEquals(SubclassChoice("Oath of Devotion"), choices.choices.value["paladin"])
        }

    @Test
    fun aPickedSubclassVersionIsShownAndClearingTheChoicePromptsAgain() =
        runTest {
            val paladin = givenPaladin()
            repository.entries[ClassPageSamples.devotionWow] =
                entry(ClassPageSamples.devotionWow, name = "Oath of Devotion", blocks = ClassPageSamples.devotionBlocks)
            val viewModel =
                DetailViewModel(paladin, repository, preferences, images, choices, recent, SavedStateHandle())
            val devotion =
                viewModel.uiState.value.classPage!!
                    .subclasses
                    .first()

            viewModel.onSubclassSelected(devotion, "WoW")
            assertEquals(
                ClassPageSamples.devotionWow,
                viewModel.uiState.value.classPage
                    ?.chosen
                    ?.id,
            )

            viewModel.onSubclassSelected(null)
            assertNull(
                viewModel.uiState.value.classPage
                    ?.chosen,
            )
            assertEquals(
                2,
                viewModel.uiState.value.classPage
                    ?.items
                    ?.count { it is ClassPageItem.ChooseSubclass },
            )
        }

    @Test
    fun otherKindsHaveNoClassPage() =
        runTest {
            repository.entry = entry(fireball)

            assertNull(
                DetailViewModel(
                    fireball,
                    repository,
                    preferences,
                    images,
                    choices,
                    recent,
                    SavedStateHandle(),
                ).uiState.value.classPage,
            )
        }

    /** The sample Paladin of [ClassPageSamples] with its subclasses, features and levels in the repository. */
    private fun givenPaladin(): EntryId {
        val paladin = EntryId("class:paladin|xphb")
        repository.entries[paladin] =
            entry(paladin, name = "Paladin", blocks = ClassPageSamples.classBlocks).copy(kind = Kind.Class)
        repository.entries[ClassPageSamples.devotion] =
            entry(ClassPageSamples.devotion, name = "Oath of Devotion", blocks = ClassPageSamples.devotionBlocks)
        repository.subclasses = ClassPageSamples.subclassRows
        repository.levels = ClassPageSamples.featureLevels + ClassPageSamples.devotionLevels
        repository.subclassLevels =
            mapOf(ClassPageSamples.devotion to setOf(3, 7), ClassPageSamples.glory to setOf(3, 7))
        return paladin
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

    private class FakeRecentEntries : RecentEntriesRepository {
        override val recent = MutableStateFlow<List<EntryId>>(emptyList())

        override suspend fun opened(id: EntryId) {
            recent.value += id
        }

        override suspend fun clear() = Unit
    }

    private class FakeSubclassChoices : SubclassChoiceRepository {
        val choices = MutableStateFlow<Map<String, SubclassChoice>>(emptyMap())

        override fun choice(className: String): Flow<SubclassChoice?> = choices.map { it[className.lowercase()] }

        override suspend fun setChoice(
            className: String,
            choice: SubclassChoice?,
        ) {
            choices.value =
                if (choice ==
                    null
                ) {
                    choices.value - className.lowercase()
                } else {
                    choices.value + (className.lowercase() to choice)
                }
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
        ): SearchHits = SearchHits()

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

        var versions: List<EntryVersion> = emptyList()
        val versionCalls = mutableListOf<EntryId>()
        var subclasses: List<EntrySummary> = emptyList()
        var levels: Map<EntryId, Int> = emptyMap()
        var subclassLevels: Map<EntryId, Set<Int>> = emptyMap()

        override suspend fun versions(
            id: EntryId,
            visibility: ContentVisibility,
        ): List<EntryVersion> = versions.also { versionCalls += id }

        override suspend fun visibleAmong(
            ids: Collection<EntryId>,
            visibility: ContentVisibility,
        ): List<EntrySummary> = subclasses.filter { it.id in ids }

        override suspend fun levels(ids: Collection<EntryId>): Map<EntryId, Int> = levels.filterKeys { it in ids }

        override suspend fun subclassFeatureLevels(subclassIds: Collection<EntryId>): Map<EntryId, Set<Int>> =
            subclassLevels.filterKeys { it in subclassIds }
    }
}
