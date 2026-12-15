package io.github.edocap2710.fiveeapp.feature.characters

import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRepository
import io.github.edocap2710.fiveeapp.core.data.character.SavedCharacter
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.MAX_CHARACTER_LEVEL
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.feature.characters.builder.LogResolver
import io.github.edocap2710.fiveeapp.feature.characters.builder.characterLevel
import io.github.edocap2710.fiveeapp.feature.characters.builder.entryIds
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The last level of a saved character, and whether it can gain another. */
data class LevelActionsUiState(
    val level: Int = 0,
    /** The class of the last level, as its name was saved. */
    val lastClass: String = "",
) {
    val canLevelUp: Boolean get() = level in 1 until MAX_CHARACTER_LEVEL

    /** The first level is the character itself: it is edited or deleted, not taken back. */
    val canUndo: Boolean get() = level > 1
}

/** State holder of the level actions of a saved character. */
class LevelActionsViewModel(
    private val characterId: Long,
    private val repository: CharacterRepository,
    private val preferences: UserPreferencesRepository,
    loader: CharacterRulesLoader,
) : ViewModel() {
    private val resolver = LogResolver(loader)

    val uiState: StateFlow<LevelActionsUiState> =
        repository
            .character(characterId)
            .map(::stateOf)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), LevelActionsUiState())

    private fun stateOf(character: SavedCharacter?): LevelActionsUiState {
        val log = character?.log ?: return LevelActionsUiState()
        val last = log.levels.lastOrNull() ?: return LevelActionsUiState()
        val id = EntryId(last.classId)
        return LevelActionsUiState(log.characterLevel, character.names[id] ?: id.fallbackName())
    }

    /** Takes the last level back from the saved character, with everything it brought. */
    fun onUndoLevel() {
        viewModelScope.launch {
            val character = repository.character(characterId).first() ?: return@launch
            val log = character.log?.takeIf { it.characterLevel > 1 } ?: return@launch
            val edition = if (log.edition == RulesEdition.Edition2014) Edition.Classic else Edition.Modern
            val visibility =
                preferences.preferences
                    .first()
                    .visibility
                    .copy(edition = edition)
            val shorter = resolver.withoutLastLevel(log, visibility).log
            val names = character.names.filterKeys { it in shorter.entryIds() }
            repository.update(characterId, character.name, shorter, names)
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/**
 * The level actions for the top bar of a saved character: gain a level, then the overflow menu, which also edits
 * the character and takes the last level back after a confirmation. It closes the bar, after any other action.
 */
@Composable
internal fun LevelActions(
    characterId: Long,
    onLevelUp: () -> Unit,
    onEdit: () -> Unit,
    onEditDetails: () -> Unit,
    viewModel: LevelActionsViewModel = koinViewModel(key = "levels-$characterId") { parametersOf(characterId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var confirming by rememberSaveable { mutableStateOf(false) }
    if (state.canLevelUp) {
        IconButton(onClick = onLevelUp) {
            Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.level_up))
        }
    }
    Box {
        IconButton(onClick = { menuOpen = true }) {
            Icon(Icons.Filled.MoreVert, contentDescription = stringResource(R.string.characters_more_options))
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.summary_edit)) },
                onClick = {
                    menuOpen = false
                    onEdit()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.details_edit)) },
                onClick = {
                    menuOpen = false
                    onEditDetails()
                },
            )
            if (state.canLevelUp) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.level_up)) },
                    onClick = {
                        menuOpen = false
                        onLevelUp()
                    },
                )
            }
            if (state.canUndo) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.level_remove, state.level)) },
                    onClick = {
                        menuOpen = false
                        confirming = true
                    },
                )
            }
        }
    }
    if (confirming) {
        AlertDialog(
            onDismissRequest = { confirming = false },
            title = { Text(stringResource(R.string.level_remove_title, state.level)) },
            text = { Text(stringResource(R.string.level_remove_text, state.lastClass)) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirming = false
                        viewModel.onUndoLevel()
                    },
                ) { Text(stringResource(R.string.level_remove, state.level)) }
            },
            dismissButton = {
                TextButton(onClick = { confirming = false }) { Text(stringResource(R.string.characters_cancel)) }
            },
        )
    }
}
