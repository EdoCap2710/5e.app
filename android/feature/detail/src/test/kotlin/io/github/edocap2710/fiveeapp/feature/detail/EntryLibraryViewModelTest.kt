package io.github.edocap2710.fiveeapp.feature.detail

import io.github.edocap2710.fiveeapp.core.model.EntryId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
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
class EntryLibraryViewModelTest {
    private val fireball = EntryId("spell:fireball|xphb")
    private val library = FakeLibraryRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun kotlinx.coroutines.test.TestScope.viewModel(): EntryLibraryViewModel =
        EntryLibraryViewModel(fireball, library).also {
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { it.uiState.collect {} }
        }

    @Test
    fun startsNotFavoriteWithoutCollections() =
        runTest {
            assertEquals(EntryLibraryUiState(), viewModel().uiState.value)
        }

    @Test
    fun toggleStarsAndUnstars() =
        runTest {
            val viewModel = viewModel()

            viewModel.onToggleFavorite()
            assertTrue(viewModel.uiState.value.isFavorite)
            assertEquals(listOf(fireball), library.favoriteIds.value)

            viewModel.onToggleFavorite()
            assertFalse(viewModel.uiState.value.isFavorite)
            assertTrue(library.favoriteIds.value.isEmpty())
        }

    @Test
    fun pickerListsCollectionsMarkingTheOnesWithTheEntry() =
        runTest {
            val first = library.createCollection("My warlock")!!
            val second = library.createCollection("Wizard")!!
            library.addToCollection(second, fireball)
            val viewModel = viewModel()

            viewModel.onOpenPicker()

            val state = viewModel.uiState.value
            assertTrue(state.pickerVisible)
            assertEquals(
                listOf(CollectionChoice(first, "My warlock", false), CollectionChoice(second, "Wizard", true)),
                state.collections,
            )
        }

    @Test
    fun togglingACollectionAddsThenRemovesTheEntry() =
        runTest {
            val id = library.createCollection("My warlock")!!
            val viewModel = viewModel()

            viewModel.onToggleCollection(id)
            assertEquals(
                listOf(fireball),
                library.collectionData.value
                    .getValue(id)
                    .second,
            )
            assertTrue(
                viewModel.uiState.value.collections
                    .single()
                    .contains,
            )

            viewModel.onToggleCollection(id)
            assertTrue(
                library.collectionData.value
                    .getValue(id)
                    .second
                    .isEmpty(),
            )
        }

    @Test
    fun creatingACollectionAddsTheEntryAndClosesTheDialog() =
        runTest {
            val viewModel = viewModel()
            viewModel.onOpenPicker()
            viewModel.onNewCollection()
            assertTrue(viewModel.uiState.value.createDialogVisible)

            viewModel.onCreateCollection("My warlock")

            val state = viewModel.uiState.value
            assertFalse(state.createDialogVisible)
            assertEquals(listOf(CollectionChoice(1, "My warlock", true)), state.collections)
        }

    @Test
    fun blankNameKeepsTheDialogOpenAndCreatesNothing() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNewCollection()

            viewModel.onCreateCollection("  ")

            assertTrue(viewModel.uiState.value.createDialogVisible)
            assertTrue(library.collectionData.value.isEmpty())
        }

    @Test
    fun dismissingHidesThePickerAndTheDialog() =
        runTest {
            val viewModel = viewModel()
            viewModel.onOpenPicker()
            viewModel.onNewCollection()

            viewModel.onDismissCreateDialog()
            viewModel.onDismissPicker()

            assertEquals(EntryLibraryUiState(), viewModel.uiState.value)
        }
}
