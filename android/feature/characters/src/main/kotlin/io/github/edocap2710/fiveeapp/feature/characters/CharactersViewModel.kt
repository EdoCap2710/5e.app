package io.github.edocap2710.fiveeapp.feature.characters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRepository
import io.github.edocap2710.fiveeapp.core.data.character.PortraitRef
import io.github.edocap2710.fiveeapp.core.data.character.SavedCharacter
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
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
            val names = character.names.mapKeys { it.key.value }
            val levels = log?.decisions?.filterIsInstance<Decision.GainClassLevel>().orEmpty()
            val classes =
                levels
                    .groupingBy { it.classId }
                    .eachCount()
                    .map { (classId, level) -> (names[classId] ?: EntryId(classId).fallbackName()) to level }
            val species =
                log
                    ?.decisions
                    ?.filterIsInstance<Decision.ChooseSpecies>()
                    ?.lastOrNull()
                    ?.speciesId
            return CharacterRow(
                id = character.id,
                name = character.name,
                species = species?.let { names[it] ?: EntryId(it).fallbackName() },
                classes = classes,
                edition = log?.edition,
                portrait = character.portrait,
            )
        }
    }
}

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
    val dialog: CharactersDialog = CharactersDialog.None,
    /** The character just deleted, offered for undo until the offer is dismissed. */
    val deleted: SavedCharacter? = null,
)

/** State holder of the characters list. */
class CharactersViewModel(
    private val repository: CharacterRepository,
) : ViewModel() {
    private data class Local(
        val dialog: CharactersDialog = CharactersDialog.None,
        val deleted: SavedCharacter? = null,
    )

    private val local = MutableStateFlow(Local())

    val uiState: StateFlow<CharactersUiState> =
        combine(repository.characters(), local) { characters, local ->
            CharactersUiState(
                loading = false,
                characters = characters.map(CharacterRow::of),
                dialog = local.dialog,
                deleted = local.deleted,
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
        viewModelScope.launch {
            val deleted = repository.delete(id)
            local.update { it.copy(deleted = deleted) }
        }
    }

    fun onUndoDelete() {
        val deleted = local.value.deleted ?: return
        local.update { it.copy(deleted = null) }
        viewModelScope.launch { repository.restore(deleted) }
    }

    fun onUndoDismissed() = local.update { it.copy(deleted = null) }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
