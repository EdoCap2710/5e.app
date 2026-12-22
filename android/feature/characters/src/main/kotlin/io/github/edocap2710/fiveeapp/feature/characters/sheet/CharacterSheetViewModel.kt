package io.github.edocap2710.fiveeapp.feature.characters.sheet

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterLibrary
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.data.sheet.AttackKind
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetLoader
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetAttack
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetItem
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetResource
import io.github.edocap2710.fiveeapp.core.data.sheet.afterLongRest
import io.github.edocap2710.fiveeapp.core.data.sheet.afterShortRest
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.rules.AttackText
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Coins
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.Inventory
import io.github.edocap2710.fiveeapp.core.rules.InventoryLine
import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import io.github.edocap2710.fiveeapp.feature.characters.inventory.CharacterEditor
import io.github.edocap2710.fiveeapp.feature.characters.inventory.ItemText
import io.github.edocap2710.fiveeapp.feature.characters.inventory.rewrite
import io.github.edocap2710.fiveeapp.feature.characters.inventory.toggleAttuned
import io.github.edocap2710.fiveeapp.feature.characters.inventory.toggleOffHand
import io.github.edocap2710.fiveeapp.feature.characters.inventory.toggleUse
import io.github.edocap2710.fiveeapp.feature.characters.inventory.withAddedAttack
import io.github.edocap2710.fiveeapp.feature.characters.inventory.withCorrectedAttack
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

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
        /** Uses spent since the last rest, by the key of the resource. */
        val spent: Map<String, Int> = emptyMap(),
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
    private val library: CharacterLibrary,
    private val sheetLoader: CharacterSheetLoader,
) : ViewModel() {
    private val editor = CharacterEditor(characterId, repository, preferences, rulesLoader, library)

    private val character = repository.character(characterId)

    /** Spending a use changes no number of the sheet, so it is not laid out again. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val evaluated: Flow<SheetUiState> =
        combine(
            character.distinctUntilChangedBy { it?.copy(spent = emptyMap(), updatedAt = 0) },
            preferences.preferences,
        ) { character, settings -> character to settings }.mapLatest { (character, settings) ->
            val log = character?.log ?: return@mapLatest SheetUiState.Unavailable
            val rules = rulesLoader.load(log, library.visibility(log, settings.visibility))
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
        }

    val uiState: StateFlow<SheetUiState> =
        combine(evaluated, character.map { it?.spent.orEmpty() }.distinctUntilChanged()) { state, spent ->
            if (state is SheetUiState.Ready) state.copy(spent = spent) else state
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), SheetUiState.Loading)

    /** Replaces computed numbers by hand and saves the character; null goes back to the computed number. */
    fun onCorrect(values: Map<StatKey, Int?>) {
        if (values.isEmpty()) return
        viewModelScope.launch { editor.edit { it.withOverrides(values) } }
    }

    // Resources

    /** The rest just taken, while it can be undone. */
    private val mutableRested = MutableStateFlow<TakenRest?>(null)
    val rested: StateFlow<TakenRest?> = mutableRested.asStateFlow()

    /** Leaves [left] uses of [resource]. */
    fun onSetLeft(
        resource: SheetResource,
        left: Int,
    ) {
        viewModelScope.launch { repository.updateSpent(characterId) { resource.withLeft(it, left) } }
    }

    /** Spends one use of [resource], or gives [change] back; counted on what is saved, so quick taps all count. */
    fun onUse(
        resource: SheetResource,
        change: Int,
    ) {
        viewModelScope.launch {
            repository.updateSpent(characterId) { resource.withLeft(it, resource.left(it) + change) }
        }
    }

    fun onRest(rest: Rest) {
        val sheet = (uiState.value as? SheetUiState.Ready)?.sheet ?: return
        viewModelScope.launch {
            var before = emptyMap<String, Int>()
            repository.updateSpent(characterId) { spent ->
                before = spent
                when (rest) {
                    Rest.Short -> sheet.resources.afterShortRest(spent)
                    Rest.Long -> sheet.resources.afterLongRest(spent)
                }
            }
            mutableRested.value = TakenRest(rest, before)
        }
    }

    fun onUndoRest() {
        val taken = mutableRested.value ?: return
        mutableRested.value = null
        viewModelScope.launch { repository.updateSpent(characterId) { taken.spentBefore } }
    }

    fun onRestSeen() {
        mutableRested.value = null
    }

    // Inventory

    /** The item just removed, while it can come back. */
    private val mutableRemoved = MutableStateFlow<RemovedItem?>(null)
    val removed: StateFlow<RemovedItem?> = mutableRemoved.asStateFlow()

    fun onToggleUse(item: SheetItem) = editInventory { it.toggleUse(item.key) }

    fun onToggleAttuned(item: SheetItem) = editInventory { it.toggleAttuned(item.key) }

    fun onToggleOffHand(item: SheetItem) = editInventory { it.toggleOffHand(item.key) }

    fun onEditItem(
        item: SheetItem,
        text: ItemText,
    ) {
        val state = uiState.value as? SheetUiState.Ready ?: return
        val entryName = item.entryId?.let { state.rules.entries[it]?.name }
        editInventory { it.rewrite(item.key, text, entryName) }
    }

    fun onRemoveItem(item: SheetItem) {
        viewModelScope.launch {
            var gone: RemovedItem? = null
            editor.editInventory { inventory ->
                val line = inventory[item.key] ?: return@editInventory inventory
                gone = RemovedItem(item.name, line, inventory.lines.indexOf(line))
                inventory.remove(item.key)
            }
            gone?.let { mutableRemoved.value = it }
        }
    }

    fun onUndoRemove() {
        val item = mutableRemoved.value ?: return
        mutableRemoved.value = null
        editInventory { it.restore(item.line, item.index) }
    }

    fun onRemoveSeen() {
        mutableRemoved.value = null
    }

    fun onCoins(coins: Coins) = editInventory { it.copy(coins = coins) }

    private fun editInventory(change: (Inventory) -> Inventory) {
        viewModelScope.launch { editor.editInventory(change) }
    }

    // Attacks

    /** Writes [text] over [attack], a new one when it is null; a null [text] undoes or removes that. */
    fun onWriteAttack(
        attack: SheetAttack?,
        text: AttackText?,
    ) {
        viewModelScope.launch {
            editor.edit { log ->
                when {
                    attack == null -> log.withAddedAttack(text)
                    attack.kind == AttackKind.ByHand -> log.withAddedAttack(text, attack.addedIndex ?: return@edit log)
                    else -> log.withCorrectedAttack(attack.key, text)
                }
            }
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}

enum class Rest { Short, Long }

/** A rest and what was spent before it, to undo it. */
data class TakenRest(
    val rest: Rest,
    val spentBefore: Map<String, Int>,
)

/** An item removed from the inventory, to put back where it was. */
data class RemovedItem(
    val name: String,
    val line: InventoryLine,
    val index: Int,
)

/** The log with at most one override per key: those of [values] replace the earlier ones, null removes them. */
internal fun CharacterLog.withOverrides(values: Map<StatKey, Int?>): CharacterLog =
    copy(
        decisions =
            decisions.filterNot { it is Decision.Override && it.key in values } +
                values.mapNotNull { (key, value) -> value?.let { Decision.Override(key, it) } },
    )
