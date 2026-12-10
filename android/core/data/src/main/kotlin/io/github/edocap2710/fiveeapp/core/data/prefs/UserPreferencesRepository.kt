package io.github.edocap2710.fiveeapp.core.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import io.github.edocap2710.fiveeapp.core.model.Edition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** User settings that are not content (phase 4 adds enabled books, theme, ...). */
data class UserPreferences(
    /** Rules edition shown when an entry has both versions (PROJECT.md: 2024 by default). */
    val edition: Edition = Edition.Modern,
)

interface UserPreferencesRepository {
    val preferences: Flow<UserPreferences>

    suspend fun setEdition(edition: Edition)
}

internal class DataStoreUserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : UserPreferencesRepository {
    override val preferences: Flow<UserPreferences> =
        dataStore.data.map { prefs ->
            UserPreferences(edition = prefs[EDITION]?.let(Edition::fromId) ?: Edition.Modern)
        }

    override suspend fun setEdition(edition: Edition) {
        dataStore.edit { it[EDITION] = edition.id }
    }

    private companion object {
        val EDITION = stringPreferencesKey("edition")
    }
}
