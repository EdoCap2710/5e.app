package io.github.edocap2710.fiveeapp.feature.favorites

import io.github.edocap2710.fiveeapp.core.model.EntryId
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CollectionViewModelTest {
    private val hex = EntryId("spell:hex|xphb")
    private val blast = EntryId("spell:eldritch blast|xphb")
    private val armor = EntryId("spell:armor of agathys|xphb")
    private val library = FakeLibraryRepository()
    private var collectionId = 0L

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private suspend fun collection(entries: List<EntryId>) {
        collectionId = library.createCollection("My warlock")!!
        entries.forEach { library.addToCollection(collectionId, it) }
    }

    private fun TestScope.viewModel(id: Long = collectionId): CollectionViewModel =
        CollectionViewModel(id, library).also { viewModel ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        }

    private fun CollectionViewModel.order(): List<EntryId> =
        (uiState.value.content as CollectionContent.Loaded).items.map { it.entryId }

    @Test
    fun loadsTheCollectionInOrderWithUnavailableItems() =
        runTest {
            library.unavailable += armor
            collection(listOf(hex, armor, blast))

            val content = viewModel().uiState.value.content as CollectionContent.Loaded

            assertEquals("My warlock", content.name)
            assertEquals(listOf(hex, armor, blast), content.items.map { it.entryId })
            assertEquals(listOf(true, false, true), content.items.map { it.isAvailable })
        }

    @Test
    fun unknownCollectionIsNotFound() =
        runTest {
            assertEquals(CollectionContent.NotFound, viewModel(id = 99).uiState.value.content)
        }

    @Test
    fun movingDownAndUpReorders() =
        runTest {
            collection(listOf(hex, blast, armor))
            val viewModel = viewModel()

            viewModel.onMoveDown(hex)
            assertEquals(listOf(blast, hex, armor), viewModel.order())

            viewModel.onMoveUp(armor)
            assertEquals(listOf(blast, armor, hex), viewModel.order())
        }

    @Test
    fun movingTheEdgesDoesNothing() =
        runTest {
            collection(listOf(hex, blast))
            val viewModel = viewModel()

            viewModel.onMoveUp(hex)
            viewModel.onMoveDown(blast)
            viewModel.onMoveUp(armor)

            assertEquals(listOf(hex, blast), viewModel.order())
        }

    @Test
    fun removesAnItem() =
        runTest {
            collection(listOf(hex, blast))
            val viewModel = viewModel()

            viewModel.onRemoveItem(hex)

            assertEquals(listOf(blast), viewModel.order())
        }

    @Test
    fun undoingARemovalPutsTheItemBackInPlaceWithItsNote() =
        runTest {
            collection(listOf(hex, blast, armor))
            library.notes[collectionId to blast] = "At will"
            val viewModel = viewModel()

            viewModel.onRemoveItem(blast)
            assertEquals(
                blast,
                viewModel.uiState.value.removedItem
                    ?.item
                    ?.entryId,
            )
            viewModel.onUndoRemoveItem()

            assertEquals(listOf(hex, blast, armor), viewModel.order())
            assertEquals("At will", library.notes[collectionId to blast])
            assertNull(viewModel.uiState.value.removedItem)
        }

    @Test
    fun dismissingTheUndoOfferForgetsTheRemovedItem() =
        runTest {
            collection(listOf(hex, blast))
            val viewModel = viewModel()

            viewModel.onRemoveItem(hex)
            viewModel.onUndoDismissed()

            assertNull(viewModel.uiState.value.removedItem)
            assertEquals(listOf(blast), viewModel.order())
        }

    @Test
    fun editingModeToggles() =
        runTest {
            collection(listOf(hex))
            val viewModel = viewModel()

            viewModel.onToggleEditing()
            assertTrue(viewModel.uiState.value.editing)

            viewModel.onToggleEditing()
            assertFalse(viewModel.uiState.value.editing)
        }

    @Test
    fun renamesFromTheDialogAndIgnoresBlank() =
        runTest {
            collection(listOf(hex))
            val viewModel = viewModel()

            viewModel.onRename()
            assertEquals(CollectionDialog.Rename("My warlock"), viewModel.uiState.value.dialog)
            viewModel.onConfirmDialog("  ")
            assertEquals(CollectionDialog.Rename("My warlock"), viewModel.uiState.value.dialog)
            viewModel.onConfirmDialog("Pact of the Chain")

            assertEquals("Pact of the Chain", (viewModel.uiState.value.content as CollectionContent.Loaded).name)
            assertEquals(CollectionDialog.None, viewModel.uiState.value.dialog)
        }

    @Test
    fun deleteAsksFirstThenMarksTheScreenDeleted() =
        runTest {
            collection(listOf(hex))
            val viewModel = viewModel()

            viewModel.onDelete()
            assertEquals(CollectionDialog.ConfirmDelete("My warlock"), viewModel.uiState.value.dialog)
            assertFalse(viewModel.uiState.value.deleted)
            viewModel.onConfirmDialog()

            assertTrue(viewModel.uiState.value.deleted)
            assertTrue(library.collectionData.value.isEmpty())
        }

    @Test
    fun savesAndClearsANote() =
        runTest {
            collection(listOf(hex))
            val viewModel = viewModel()
            val item = (viewModel.uiState.value.content as CollectionContent.Loaded).items.single()

            viewModel.onEditNote(item)
            assertEquals(CollectionDialog.EditNote(hex, ""), viewModel.uiState.value.dialog)
            viewModel.onConfirmDialog(" ritual ")
            assertEquals("ritual", library.notes[collectionId to hex])

            viewModel.onEditNote(item)
            viewModel.onConfirmDialog("")
            assertNull(library.notes[collectionId to hex])
        }
}
