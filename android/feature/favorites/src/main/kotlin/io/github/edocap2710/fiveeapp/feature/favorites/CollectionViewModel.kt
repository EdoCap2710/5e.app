package io.github.edocap2710.fiveeapp.feature.favorites

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.library.CollectionItem
import io.github.edocap2710.fiveeapp.core.data.library.LibraryRepository
import io.github.edocap2710.fiveeapp.core.model.EntryId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

sealed interface CollectionContent {
    data object Loading : CollectionContent

    /** The collection does not exist (anymore). */
    data object NotFound : CollectionContent

    data class Loaded(
        val name: String,
        /** In the user's order; entries missing from the content database have a `null` entry. */
        val items: List<CollectionItem>,
    ) : CollectionContent
}

sealed interface CollectionDialog {
    data object None : CollectionDialog

    data class Rename(
        val currentName: String,
    ) : CollectionDialog

    data class ConfirmDelete(
        val name: String,
    ) : CollectionDialog

    data class EditNote(
        val entryId: EntryId,
        val currentNote: String,
    ) : CollectionDialog
}

/** An item just removed from the collection, with what is needed to put it back. */
data class RemovedItem(
    val item: CollectionItem,
    /** The order of the collection before the removal. */
    val order: List<EntryId>,
)

data class CollectionUiState(
    val content: CollectionContent = CollectionContent.Loading,
    /** Reorder mode: rows show move and remove buttons instead of opening the entry. */
    val editing: Boolean = false,
    val dialog: CollectionDialog = CollectionDialog.None,
    /** The collection was deleted from this screen: the route navigates back. */
    val deleted: Boolean = false,
    /** The item just removed, offered for undo until the offer is dismissed. */
    val removedItem: RemovedItem? = null,
)

/** State holder of one collection: its items, reordering, notes, rename and delete. */
class CollectionViewModel(
    private val collectionId: Long,
    private val library: LibraryRepository,
) : ViewModel() {
    private data class Local(
        val editing: Boolean = false,
        val dialog: CollectionDialog = CollectionDialog.None,
        val deleted: Boolean = false,
        val removedItem: RemovedItem? = null,
    )

    private val local = MutableStateFlow(Local())

    val uiState: StateFlow<CollectionUiState> =
        combine(library.collection(collectionId), local) { collection, local ->
            CollectionUiState(
                content =
                    if (collection == null) {
                        CollectionContent.NotFound
                    } else {
                        CollectionContent.Loaded(collection.name, collection.items)
                    },
                editing = local.editing,
                dialog = local.dialog,
                deleted = local.deleted,
                removedItem = local.removedItem,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CollectionUiState())

    private val items: List<CollectionItem>
        get() = (uiState.value.content as? CollectionContent.Loaded)?.items.orEmpty()

    fun onToggleEditing() = local.update { it.copy(editing = !it.editing) }

    fun onMoveUp(id: EntryId) = move(id, -1)

    fun onMoveDown(id: EntryId) = move(id, 1)

    private fun move(
        id: EntryId,
        offset: Int,
    ) {
        val order = items.map { it.entryId }.toMutableList()
        val from = order.indexOf(id)
        val to = from + offset
        if (from < 0 || to !in order.indices) return
        order.add(to, order.removeAt(from))
        viewModelScope.launch { library.reorderCollection(collectionId, order) }
    }

    fun onRemoveItem(id: EntryId) {
        val item = items.firstOrNull { it.entryId == id } ?: return
        local.update { it.copy(removedItem = RemovedItem(item, items.map(CollectionItem::entryId))) }
        viewModelScope.launch { library.removeFromCollection(collectionId, id) }
    }

    /** Puts the last removed item back, with its note and in its place. */
    fun onUndoRemoveItem() {
        val removed = local.value.removedItem ?: return
        local.update { it.copy(removedItem = null) }
        val id = removed.item.entryId
        viewModelScope.launch {
            library.addToCollection(collectionId, id)
            removed.item.note?.let { library.setItemNote(collectionId, id, it) }
            library.reorderCollection(collectionId, removed.order)
        }
    }

    /** The undo offer was dismissed or timed out. */
    fun onUndoDismissed() = local.update { it.copy(removedItem = null) }

    fun onEditNote(item: CollectionItem) =
        local.update { it.copy(dialog = CollectionDialog.EditNote(item.entryId, item.note.orEmpty())) }

    fun onRename() {
        val name = (uiState.value.content as? CollectionContent.Loaded)?.name ?: return
        local.update { it.copy(dialog = CollectionDialog.Rename(name)) }
    }

    fun onDelete() {
        val name = (uiState.value.content as? CollectionContent.Loaded)?.name ?: return
        local.update { it.copy(dialog = CollectionDialog.ConfirmDelete(name)) }
    }

    fun onDismissDialog() = local.update { it.copy(dialog = CollectionDialog.None) }

    /** Confirms the open dialog; a blank name keeps the rename dialog open, a blank note clears the note. */
    fun onConfirmDialog(text: String = "") {
        when (val dialog = local.value.dialog) {
            CollectionDialog.None -> {}

            is CollectionDialog.Rename -> {
                if (text.isNotBlank()) {
                    viewModelScope.launch { library.renameCollection(collectionId, text) }
                    onDismissDialog()
                }
            }

            is CollectionDialog.ConfirmDelete -> {
                viewModelScope.launch {
                    library.deleteCollection(collectionId)
                    local.update { it.copy(deleted = true) }
                }
                onDismissDialog()
            }

            is CollectionDialog.EditNote -> {
                viewModelScope.launch { library.setItemNote(collectionId, dialog.entryId, text) }
                onDismissDialog()
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
