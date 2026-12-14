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
class FavoritesViewModelTest {
    private val fireball = EntryId("spell:fireball|xphb")
    private val shield = EntryId("spell:shield|xphb")
    private val library = FakeLibraryRepository()

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun TestScope.viewModel(): FavoritesViewModel =
        FavoritesViewModel(library).also { viewModel ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiState.collect {} }
        }

    @Test
    fun startsEmptyOnTheFavoritesTab() =
        runTest {
            assertEquals(FavoritesUiState(), viewModel().uiState.value)
        }

    @Test
    fun listsFavoritesAndFlagsUnavailableOnes() =
        runTest {
            library.unavailable += shield
            library.setFavorite(fireball, true)
            library.setFavorite(shield, true)

            val favorites = viewModel().uiState.value.favorites

            assertEquals(listOf(fireball, shield), favorites.map { it.entryId })
            assertEquals(listOf(true, false), favorites.map { it.isAvailable })
        }

    @Test
    fun removingAFavoriteUnstarsIt() =
        runTest {
            library.setFavorite(fireball, true)
            val viewModel = viewModel()

            viewModel.onRemoveFavorite(fireball)

            assertTrue(
                viewModel.uiState.value.favorites
                    .isEmpty(),
            )
        }

    @Test
    fun undoingARemovalRestoresTheFavoriteWithItsTime() =
        runTest {
            library.setFavorite(fireball, true)
            val viewModel = viewModel()

            viewModel.onRemoveFavorite(fireball)
            assertEquals(
                fireball,
                viewModel.uiState.value.removedFavorite
                    ?.entryId,
            )
            viewModel.onUndoRemoveFavorite()

            assertEquals(
                listOf(fireball),
                viewModel.uiState.value.favorites
                    .map { it.entryId },
            )
            assertEquals(0L, library.restoredAt[fireball])
            assertNull(viewModel.uiState.value.removedFavorite)
        }

    @Test
    fun dismissingTheUndoOfferKeepsTheFavoriteRemoved() =
        runTest {
            library.setFavorite(fireball, true)
            val viewModel = viewModel()

            viewModel.onRemoveFavorite(fireball)
            viewModel.onUndoDismissed()

            assertNull(viewModel.uiState.value.removedFavorite)
            assertTrue(
                viewModel.uiState.value.favorites
                    .isEmpty(),
            )
        }

    @Test
    fun selectingATabSwitchesTheList() =
        runTest {
            val viewModel = viewModel()

            viewModel.onSelectTab(FavoritesTab.Collections)

            assertEquals(FavoritesTab.Collections, viewModel.uiState.value.tab)
        }

    @Test
    fun createsACollectionFromTheDialog() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNewCollection()
            assertEquals(FavoritesDialog.Create, viewModel.uiState.value.dialog)

            viewModel.onConfirmDialog("My warlock")

            assertEquals(FavoritesDialog.None, viewModel.uiState.value.dialog)
            assertEquals(
                listOf("My warlock"),
                viewModel.uiState.value.collections
                    .map { it.name },
            )
        }

    @Test
    fun blankNameKeepsTheCreateDialogOpen() =
        runTest {
            val viewModel = viewModel()
            viewModel.onNewCollection()

            viewModel.onConfirmDialog("   ")

            assertEquals(FavoritesDialog.Create, viewModel.uiState.value.dialog)
            assertTrue(
                viewModel.uiState.value.collections
                    .isEmpty(),
            )
        }

    @Test
    fun renamesACollection() =
        runTest {
            val id = library.createCollection("Old")!!
            val viewModel = viewModel()

            viewModel.onRenameCollection(
                viewModel.uiState.value.collections
                    .single(),
            )
            assertEquals(FavoritesDialog.Rename(id, "Old"), viewModel.uiState.value.dialog)
            viewModel.onConfirmDialog("New")

            assertEquals(
                listOf("New"),
                viewModel.uiState.value.collections
                    .map { it.name },
            )
            assertEquals(FavoritesDialog.None, viewModel.uiState.value.dialog)
        }

    @Test
    fun deleteNeedsConfirmation() =
        runTest {
            val id = library.createCollection("Doomed")!!
            val viewModel = viewModel()

            viewModel.onDeleteCollection(
                viewModel.uiState.value.collections
                    .single(),
            )
            assertEquals(FavoritesDialog.ConfirmDelete(id, "Doomed"), viewModel.uiState.value.dialog)
            assertEquals(1, viewModel.uiState.value.collections.size)

            viewModel.onConfirmDialog()

            assertTrue(
                viewModel.uiState.value.collections
                    .isEmpty(),
            )
            assertEquals(FavoritesDialog.None, viewModel.uiState.value.dialog)
        }

    @Test
    fun dismissingTheDeleteDialogKeepsTheCollection() =
        runTest {
            library.createCollection("Safe")
            val viewModel = viewModel()
            viewModel.onDeleteCollection(
                viewModel.uiState.value.collections
                    .single(),
            )

            viewModel.onDismissDialog()

            assertEquals(1, viewModel.uiState.value.collections.size)
            assertFalse(viewModel.uiState.value.dialog is FavoritesDialog.ConfirmDelete)
        }
}
