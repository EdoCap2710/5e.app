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

data class CollectionUiState(
    val content: CollectionContent = CollectionContent.Loading,
    /** Reorder mode: rows show move and remove buttons instead of opening the entry. */
    val editing: Boolean = false,
    val dialog: CollectionDialog = CollectionDialog.None,
    /** The collection was deleted from this screen: the route navigates back. */
    val deleted: Boolean = false,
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
        viewModelScope.launch { library.removeFromCollection(collectionId, id) }
    }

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
