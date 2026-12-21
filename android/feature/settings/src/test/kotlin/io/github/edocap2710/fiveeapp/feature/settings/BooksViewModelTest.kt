package io.github.edocap2710.fiveeapp.feature.settings

import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.BookScope
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.SourceType
import io.github.edocap2710.fiveeapp.core.ui.books.BookChange
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BooksViewModelTest {
    private val preferences = FakePreferences()
    private val core = BookPreset(Edition.Modern, BookScope.Core)
    private val presets = FakeBookPresets()
    private val books =
        listOf(
            book("PHB", Edition.Classic, SourceType.Core, "Player's Handbook (2014)"),
            book("XGE", Edition.Classic, SourceType.Supplement, "Xanathar's Guide"),
            book("XPHB", Edition.Modern, SourceType.Core, "Player's Handbook (2024)"),
            book("XDMG", Edition.Modern, SourceType.Core, "Dungeon Master's Guide (2024)"),
            book("HotB", Edition.Modern, SourceType.Adventure),
        )

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(): BooksViewModel =
        BooksViewModel(FakeEntryRepository(books), preferences, presets).also { viewModel ->
            backgroundScope.launch { viewModel.uiState.collect {} }
        }

    private fun BooksViewModel.loaded() = uiState.value as BooksUiState.Loaded

    @Test
    fun sectionsGoByEditionNewestFirstThenByType() =
        runTest(UnconfinedTestDispatcher()) {
            val sections = viewModel().loaded().shelf.sections

            assertEquals(
                listOf(
                    Edition.Modern to SourceType.Core,
                    Edition.Modern to SourceType.Adventure,
                    Edition.Classic to SourceType.Core,
                    Edition.Classic to SourceType.Supplement,
                ),
                sections.map { it.edition to it.type },
            )
            assertEquals(listOf("XDMG", "XPHB"), sections.first().books.map { it.book.id })
        }

    @Test
    fun toggleStoresDisabledSources() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()

            viewModel.onChange(BookChange.Toggle("PHB", false))
            viewModel.onChange(BookChange.Toggle("XGE", false))
            viewModel.onChange(BookChange.Toggle("PHB", true))

            assertEquals(setOf("XGE"), preferences.current.value.disabledSources)
            assertEquals(4, viewModel.loaded().shelf.enabledCount)
        }

    @Test
    fun allOrNoneOfTheBooksCanBeTurnedOn() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = viewModel()

            viewModel.onChange(BookChange.None)
            assertEquals(books.map { it.id }.toSet(), preferences.current.value.disabledSources)

            viewModel.onChange(BookChange.All)
            assertEquals(emptySet<String>(), preferences.current.value.disabledSources)
        }

    @Test
    fun presetsAreShownAndApplied() =
        runTest(UnconfinedTestDispatcher()) {
            presets.books = mapOf(core to books.filter { it.id.startsWith("X") && it.edition == Edition.Modern })
            val viewModel = viewModel()
            assertEquals(presets.books, viewModel.loaded().shelf.presets)
            assertEquals(null, viewModel.loaded().shelf.preset)

            viewModel.onChange(BookChange.Preset(core))

            assertEquals(core, viewModel.loaded().shelf.preset)
        }

    @Test
    fun withoutContentThereAreNoBooks() =
        runTest(UnconfinedTestDispatcher()) {
            val viewModel = BooksViewModel(FakeEntryRepository(), preferences, FakeBookPresets())
            backgroundScope.launch { viewModel.uiState.collect {} }

            assertEquals(BooksUiState.ContentUnavailable, viewModel.uiState.value)
        }
}
