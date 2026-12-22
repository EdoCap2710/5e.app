package io.github.edocap2710.fiveeapp.core.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.edocap2710.fiveeapp.core.model.EntryId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** The entry pages opened lately, offered by the search before anything is typed. */
interface RecentEntriesRepository {
    /** The last pages opened, newest first, each once. */
    val recent: Flow<List<EntryId>>

    /** The page of [id] was opened. */
    suspend fun opened(id: EntryId)

    suspend fun clear()
}

/** [RecentEntriesRepository] in the user's settings DataStore, one line per entry. */
internal class DataStoreRecentEntriesRepository(
    private val dataStore: DataStore<Preferences>,
) : RecentEntriesRepository {
    override val recent: Flow<List<EntryId>> =
        dataStore.data.map { it[KEY].orEmpty().toIds() }.distinctUntilChanged()

    override suspend fun opened(id: EntryId) {
        dataStore.edit { prefs ->
            val ids = listOf(id) + prefs[KEY].orEmpty().toIds().filter { it != id }
            prefs[KEY] = ids.take(LIMIT).joinToString("\n") { it.value }
        }
    }

    override suspend fun clear() {
        dataStore.edit { it.remove(KEY) }
    }

    private fun String.toIds(): List<EntryId> = lines().filter { it.isNotBlank() }.map(::EntryId)

    internal companion object {
        const val LIMIT = 20
        private val KEY = stringPreferencesKey("recent_entries")
    }
}
