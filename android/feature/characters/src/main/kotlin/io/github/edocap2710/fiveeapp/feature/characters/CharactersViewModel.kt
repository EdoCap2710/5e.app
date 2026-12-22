package io.github.edocap2710.fiveeapp.feature.characters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.character.CharacterDraft
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRepository
import io.github.edocap2710.fiveeapp.core.data.character.PortraitRef
import io.github.edocap2710.fiveeapp.core.data.character.SavedCharacter
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.feature.characters.builder.DraftSaving
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One character of the list, with what its row shows. */
data class CharacterRow(
    val id: Long,
    val name: String,
    /** Species name, if chosen. */
    val species: String?,
    /** Class names with their levels, first class first. */
    val classes: List<Pair<String, Int>>,
    /** Null when the character was saved by a newer app version and cannot be read. */
    val edition: RulesEdition?,
    val portrait: PortraitRef? = null,
) {
    companion object {
        fun of(character: SavedCharacter): CharacterRow {
            val log = character.log
            return CharacterRow(
                id = character.id,
                name = character.name,
                species = log?.speciesName(character.names),
                classes = log?.classNames(character.names).orEmpty(),
                edition = log?.edition,
                portrait = character.portrait,
            )
        }
    }
}

/** A new character left in the builder, with what its row shows. */
data class DraftRow(
    val key: String,
    /** Empty while it has none. */
    val name: String,
    val species: String?,
    val classes: List<Pair<String, Int>>,
    val edition: RulesEdition,
) {
    companion object {
        fun of(draft: CharacterDraft): DraftRow {
            val log = draft.document.toLog()
            val names = draft.document.entryNames()
            return DraftRow(draft.key, draft.name, log.speciesName(names), log.classNames(names), log.edition)
        }
    }
}

private fun CharacterLog.speciesName(names: Map<EntryId, String>): String? =
    decisions
        .filterIsInstance<Decision.ChooseSpecies>()
        .lastOrNull()
        ?.let { EntryId(it.speciesId) }
        ?.let { names[it] ?: it.fallbackName() }

private fun CharacterLog.classNames(names: Map<EntryId, String>): List<Pair<String, Int>> =
    levels
        .groupingBy { EntryId(it.classId) }
        .eachCount()
        .map { (classId, level) -> (names[classId] ?: classId.fallbackName()) to level }

/** The dialog the list shows, if any. */
sealed interface CharactersDialog {
    data object None : CharactersDialog

    data class Rename(
        val id: Long,
        val currentName: String,
    ) : CharactersDialog
}

data class CharactersUiState(
    val loading: Boolean = true,
    val characters: List<CharacterRow> = emptyList(),
    val drafts: List<DraftRow> = emptyList(),
    val dialog: CharactersDialog = CharactersDialog.None,
    /** The character just deleted, offered for undo until the offer is dismissed. */
    val deleted: SavedCharacter? = null,
    /** True while the draft just deleted is offered for undo. */
    val draftDeleted: Boolean = false,
)

/** State holder of the characters list. */
class CharactersViewModel(
    private val repository: CharacterRepository,
    private val drafting: DraftSaving,
) : ViewModel() {
    private data class Local(
        val dialog: CharactersDialog = CharactersDialog.None,
        val deleted: SavedCharacter? = null,
        /** The draft out of the list that is deleted once it can no longer be undone. */
        val draftToDelete: String? = null,
    )

    private val local = MutableStateFlow(Local())

    val uiState: StateFlow<CharactersUiState> =
        combine(repository.characters(), drafting.drafts(), local) { characters, drafts, local ->
            CharactersUiState(
                loading = false,
                characters = characters.map(CharacterRow::of),
                drafts = drafts.filter { it.key != local.draftToDelete }.map(DraftRow::of),
                dialog = local.dialog,
                deleted = local.deleted,
                draftDeleted = local.draftToDelete != null,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), CharactersUiState())

    fun onRename(row: CharacterRow) = local.update { it.copy(dialog = CharactersDialog.Rename(row.id, row.name)) }

    fun onDismissDialog() = local.update { it.copy(dialog = CharactersDialog.None) }

    /** Confirms the rename dialog; a blank name keeps it open. */
    fun onConfirmRename(name: String) {
        val dialog = local.value.dialog as? CharactersDialog.Rename ?: return
        if (name.isBlank()) return
        viewModelScope.launch { repository.rename(dialog.id, name) }
        onDismissDialog()
    }

    fun onDelete(id: Long) {
        deleteDraft()
        viewModelScope.launch {
            val deleted = repository.delete(id)
            local.update { it.copy(deleted = deleted) }
        }
    }

    fun onDeleteDraft(key: String) {
        deleteDraft()
        local.update { it.copy(deleted = null, draftToDelete = key) }
    }

    /** Deletes the draft that was only out of the list. */
    private fun deleteDraft() {
        val key = local.value.draftToDelete ?: return
        drafting.delete(key)
        local.update { it.copy(draftToDelete = null) }
    }

    fun onUndoDelete() {
        if (local.value.draftToDelete != null) {
            local.update { it.copy(draftToDelete = null) }
            return
        }
        val deleted = local.value.deleted ?: return
        local.update { it.copy(deleted = null) }
        viewModelScope.launch { repository.restore(deleted) }
    }

    fun onUndoDismissed() {
        deleteDraft()
        local.update { it.copy(deleted = null) }
    }

    override fun onCleared() = deleteDraft()

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
