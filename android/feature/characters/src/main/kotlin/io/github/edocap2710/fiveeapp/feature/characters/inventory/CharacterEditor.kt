package io.github.edocap2710.fiveeapp.feature.characters.inventory

import io.github.edocap2710.fiveeapp.core.data.character.CharacterRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Inventory
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.withInventory
import io.github.edocap2710.fiveeapp.feature.characters.builder.entryIds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Changes a saved character in place, from the sheet or the item picker. Every change reads the character,
 * edits its log and writes it back, so they go one at a time, whichever screen asks.
 */
internal class CharacterEditor(
    private val characterId: Long,
    private val repository: CharacterRepository,
    private val preferences: UserPreferencesRepository,
    private val rulesLoader: CharacterRulesLoader,
) {
    /** Saves the log [change] makes, with the names of the entries it adds. */
    suspend fun edit(change: suspend (CharacterLog) -> CharacterLog) =
        changes.withLock {
            val saved = repository.character(characterId).first() ?: return@withLock
            val log = saved.log ?: return@withLock
            val changed = change(log)
            if (changed == log) return@withLock
            val added = rulesLoader.entries(changed.entryIds() - saved.names.keys).mapValues { it.value.name }
            repository.update(characterId, saved.name, changed, saved.names + added)
        }

    /** Saves the inventory [change] makes; the first change turns the starting equipment into an inventory. */
    suspend fun editInventory(change: (Inventory) -> Inventory) =
        edit { log ->
            val before = rules(log).inventoryOf(log)
            val after = change(before)
            if (after == before) log else log.withInventory(after)
        }

    /** The rules of [log] under the books of the settings and the edition of the character. */
    suspend fun rules(log: CharacterLog): CharacterRules {
        val edition = if (log.edition == RulesEdition.Edition2014) Edition.Classic else Edition.Modern
        val visibility =
            preferences.preferences
                .first()
                .visibility
                .copy(edition = edition)
        return rulesLoader.load(log, visibility)
    }

    private companion object {
        /** One for every editor: the sheet stays open under the item picker. */
        val changes = Mutex()
    }
}
