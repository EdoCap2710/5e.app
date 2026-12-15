package io.github.edocap2710.fiveeapp.feature.characters.sheet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetLoader
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** What the sheet of a saved character shows. */
sealed interface SheetUiState {
    data object Loading : SheetUiState

    /** Deleted, or saved by a newer app version. */
    data object Unavailable : SheetUiState

    data class Ready(
        val sheet: CharacterSheetModel,
        /** The decisions of the character, to tell at which level something is open. */
        val log: CharacterLog = CharacterLog(sheet.edition),
        /** Names the choices that [pending] and [problems] are about. */
        val rules: CharacterRules = CharacterRules.Empty,
        val pending: List<PendingDecision> = emptyList(),
        val problems: List<RulesProblem> = emptyList(),
    ) : SheetUiState
}

/**
 * State holder of the sheet of a saved character: its log evaluated by the rules engine with the current
 * content and laid out as a [CharacterSheetModel]. Numbers the player corrects are saved in the log.
 */
class CharacterSheetViewModel(
    private val characterId: Long,
    private val repository: CharacterRepository,
    preferences: UserPreferencesRepository,
    private val rulesLoader: CharacterRulesLoader,
    private val sheetLoader: CharacterSheetLoader,
) : ViewModel() {
    /** Corrections are read-modify-write: one at a time. */
    private val corrections = Mutex()

    @OptIn(ExperimentalCoroutinesApi::class)
    val uiState: StateFlow<SheetUiState> =
        combine(repository.character(characterId), preferences.preferences) { character, settings ->
            character to settings
        }.mapLatest { (character, settings) ->
            val log = character?.log ?: return@mapLatest SheetUiState.Unavailable
            val edition = if (log.edition == RulesEdition.Edition2014) Edition.Classic else Edition.Modern
            val rules = rulesLoader.load(log, settings.visibility.copy(edition = edition))
            val evaluation = rules.evaluate(log)
            SheetUiState.Ready(
                sheet =
                    sheetLoader.load(
                        name = character.name,
                        log = log,
                        rules = rules,
                        sheet = evaluation.sheet,
                        names = character.names,
                        profile = character.profile,
                        portrait = character.portrait,
                    ),
                log = log,
                rules = rules,
                pending = evaluation.pending,
                problems = evaluation.problems,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SheetUiState.Loading)

    /** Replaces computed numbers by hand and saves the character; null goes back to the computed number. */
    fun onCorrect(values: Map<StatKey, Int?>) {
        if (values.isEmpty()) return
        viewModelScope.launch {
            corrections.withLock {
                val saved = repository.character(characterId).first() ?: return@withLock
                val log = saved.log ?: return@withLock
                repository.update(characterId, saved.name, log.withOverrides(values), saved.names)
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

/** The log with at most one override per key: those of [values] replace the earlier ones, null removes them. */
internal fun CharacterLog.withOverrides(values: Map<StatKey, Int?>): CharacterLog =
    copy(
        decisions =
            decisions.filterNot { it is Decision.Override && it.key in values } +
                values.mapNotNull { (key, value) -> value?.let { Decision.Override(key, it) } },
    )
