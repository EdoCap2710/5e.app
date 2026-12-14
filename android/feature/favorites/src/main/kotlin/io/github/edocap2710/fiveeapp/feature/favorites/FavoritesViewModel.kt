package io.github.edocap2710.fiveeapp.feature.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.library.CollectionSummary
import io.github.edocap2710.fiveeapp.core.data.library.FavoriteItem
import io.github.edocap2710.fiveeapp.core.data.library.LibraryRepository
import io.github.edocap2710.fiveeapp.core.model.EntryId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FavoritesTab { Favorites, Collections }

/** The dialog the screen shows above the lists, if any. */
sealed interface FavoritesDialog {
    data object None : FavoritesDialog

    data object Create : FavoritesDialog

    data class Rename(
        val collectionId: Long,
        val currentName: String,
    ) : FavoritesDialog

    data class ConfirmDelete(
        val collectionId: Long,
        val name: String,
    ) : FavoritesDialog
}

data class FavoritesUiState(
    val tab: FavoritesTab = FavoritesTab.Favorites,
    /** Most recently starred first; entries missing from the content database have a `null` entry. */
    val favorites: List<FavoriteItem> = emptyList(),
    val collections: List<CollectionSummary> = emptyList(),
    val dialog: FavoritesDialog = FavoritesDialog.None,
    /** The favorite just removed from the list, offered for undo until the offer is dismissed. */
    val removedFavorite: FavoriteItem? = null,
)

/** State holder of the favorites screen: the starred entries and the list of collections. */
class FavoritesViewModel(
    private val library: LibraryRepository,
) : ViewModel() {
    private data class Local(
        val tab: FavoritesTab = FavoritesTab.Favorites,
        val dialog: FavoritesDialog = FavoritesDialog.None,
        val removedFavorite: FavoriteItem? = null,
    )

    private val local = MutableStateFlow(Local())

    val uiState: StateFlow<FavoritesUiState> =
        combine(library.favorites(), library.collections(), local) { favorites, collections, local ->
            FavoritesUiState(
                tab = local.tab,
                favorites = favorites,
                collections = collections,
                dialog = local.dialog,
                removedFavorite = local.removedFavorite,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), FavoritesUiState())

    fun onSelectTab(tab: FavoritesTab) = local.update { it.copy(tab = tab) }

    fun onRemoveFavorite(id: EntryId) {
        val removed = uiState.value.favorites.firstOrNull { it.entryId == id }
        local.update { it.copy(removedFavorite = removed) }
        viewModelScope.launch { library.setFavorite(id, false) }
    }

    /** Puts the last removed favorite back where it was. */
    fun onUndoRemoveFavorite() {
        val removed = local.value.removedFavorite ?: return
        local.update { it.copy(removedFavorite = null) }
        viewModelScope.launch { library.restoreFavorite(removed.entryId, removed.addedAt) }
    }

    /** The undo offer was dismissed or timed out. */
    fun onUndoDismissed() = local.update { it.copy(removedFavorite = null) }

    fun onNewCollection() = local.update { it.copy(dialog = FavoritesDialog.Create) }

    fun onRenameCollection(collection: CollectionSummary) =
        local.update { it.copy(dialog = FavoritesDialog.Rename(collection.id, collection.name)) }

    fun onDeleteCollection(collection: CollectionSummary) =
        local.update { it.copy(dialog = FavoritesDialog.ConfirmDelete(collection.id, collection.name)) }

    fun onDismissDialog() = local.update { it.copy(dialog = FavoritesDialog.None) }

    /** Confirms the open dialog; a blank name keeps a naming dialog open. */
    fun onConfirmDialog(text: String = "") {
        when (val dialog = local.value.dialog) {
            FavoritesDialog.None -> {}

            FavoritesDialog.Create -> {
                if (text.isNotBlank()) {
                    viewModelScope.launch { library.createCollection(text) }
                    onDismissDialog()
                }
            }

            is FavoritesDialog.Rename -> {
                if (text.isNotBlank()) {
                    viewModelScope.launch { library.renameCollection(dialog.collectionId, text) }
                    onDismissDialog()
                }
            }

            is FavoritesDialog.ConfirmDelete -> {
                viewModelScope.launch { library.deleteCollection(dialog.collectionId) }
                onDismissDialog()
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
