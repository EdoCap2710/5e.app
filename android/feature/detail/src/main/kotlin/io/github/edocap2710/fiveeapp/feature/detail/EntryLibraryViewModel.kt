package io.github.edocap2710.fiveeapp.feature.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.library.LibraryRepository
import io.github.edocap2710.fiveeapp.core.model.EntryId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A collection offered by the "add to collection" sheet. */
data class CollectionChoice(
    val id: Long,
    val name: String,
    /** The entry is already in this collection. */
    val contains: Boolean,
)

data class EntryLibraryUiState(
    val isFavorite: Boolean = false,
    val collections: List<CollectionChoice> = emptyList(),
    val pickerVisible: Boolean = false,
    val createDialogVisible: Boolean = false,
)

/**
 * State holder of the library actions of one entry's detail page: the star toggle and the
 * "add to collection" picker. Kept apart from [DetailViewModel] because it only needs the user
 * database, not the content.
 */
class EntryLibraryViewModel(
    private val entryId: EntryId,
    private val library: LibraryRepository,
) : ViewModel() {
    private data class Ui(
        val pickerVisible: Boolean = false,
        val createDialogVisible: Boolean = false,
    )

    private val ui = MutableStateFlow(Ui())

    val uiState: StateFlow<EntryLibraryUiState> =
        combine(
            library.isFavorite(entryId),
            library.collections(),
            library.collectionsContaining(entryId),
            ui,
        ) { isFavorite, collections, containing, ui ->
            EntryLibraryUiState(
                isFavorite = isFavorite,
                collections = collections.map { CollectionChoice(it.id, it.name, it.id in containing) },
                pickerVisible = ui.pickerVisible,
                createDialogVisible = ui.createDialogVisible,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), EntryLibraryUiState())

    fun onToggleFavorite() {
        viewModelScope.launch { library.setFavorite(entryId, !uiState.value.isFavorite) }
    }

    fun onOpenPicker() = ui.update { it.copy(pickerVisible = true) }

    fun onDismissPicker() = ui.update { it.copy(pickerVisible = false) }

    /** Adds the entry to the collection, or removes it when it is already there. */
    fun onToggleCollection(collectionId: Long) {
        val contains =
            uiState.value.collections
                .firstOrNull { it.id == collectionId }
                ?.contains ?: return
        viewModelScope.launch {
            if (contains) {
                library.removeFromCollection(collectionId, entryId)
            } else {
                library.addToCollection(collectionId, entryId)
            }
        }
    }

    fun onNewCollection() = ui.update { it.copy(createDialogVisible = true) }

    fun onDismissCreateDialog() = ui.update { it.copy(createDialogVisible = false) }

    /** Creates a collection named [name] holding this entry; a blank name keeps the dialog open. */
    fun onCreateCollection(name: String) {
        if (name.isBlank()) return
        viewModelScope.launch {
            library.createCollection(name)?.let { library.addToCollection(it, entryId) }
            ui.update { it.copy(createDialogVisible = false) }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
