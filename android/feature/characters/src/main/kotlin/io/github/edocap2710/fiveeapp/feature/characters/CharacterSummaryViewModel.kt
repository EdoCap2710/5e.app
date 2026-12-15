package io.github.edocap2710.fiveeapp.feature.characters

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRepository
import io.github.edocap2710.fiveeapp.core.data.character.SavedCharacter
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.rules.Evaluation
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn

/** The computed character of the summary screen. */
sealed interface SummaryUiState {
    data object Loading : SummaryUiState

    /** Deleted, or saved by a newer app version. */
    data object Unavailable : SummaryUiState

    data class Ready(
        val character: SavedCharacter,
        val rules: CharacterRules,
        val evaluation: Evaluation,
    ) : SummaryUiState
}

/**
 * State holder of the summary of a saved character: its log evaluated by the rules engine with the
 * current content. A minimal stand-in for the full character sheet.
 */
class CharacterSummaryViewModel(
    characterId: Long,
    repository: CharacterRepository,
    preferences: UserPreferencesRepository,
    private val loader: CharacterRulesLoader,
) : ViewModel() {
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<SummaryUiState> =
        combine(repository.character(characterId), preferences.preferences) { character, settings ->
            character to
                settings
        }.mapLatest { (character, settings) ->
            val log = character?.log ?: return@mapLatest SummaryUiState.Unavailable
            val edition = if (log.edition == RulesEdition.Edition2014) Edition.Classic else Edition.Modern
            val rules = loader.load(log, settings.visibility.copy(edition = edition))
            SummaryUiState.Ready(character, rules, rules.evaluate(log))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SummaryUiState.Loading)

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
