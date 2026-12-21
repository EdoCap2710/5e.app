package io.github.edocap2710.fiveeapp.core.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** User settings that are not content (theme and data updates come later). */
data class UserPreferences(
    /** Rules edition shown when an entry has both versions (PROJECT.md: 2024 by default). */
    val edition: Edition = Edition.Modern,
    /**
     * Source ids the user turned off. Stored as disabled rather than enabled, so books added by a
     * content update start enabled.
     */
    val disabledSources: Set<String> = emptySet(),
) {
    /** What lists, searches and counts show under these settings. */
    val visibility: ContentVisibility get() = ContentVisibility(edition, disabledSources)
}

interface UserPreferencesRepository {
    val preferences: Flow<UserPreferences>

    suspend fun setEdition(edition: Edition)

    /** Replaces the disabled sources with [transform] of the current ones, atomically, and leaves any book preset. */
    suspend fun updateDisabledSources(transform: (Set<String>) -> Set<String>)
}

internal class DataStoreUserPreferencesRepository(
    private val dataStore: DataStore<Preferences>,
) : UserPreferencesRepository {
    override val preferences: Flow<UserPreferences> =
        dataStore.data.map { prefs ->
            UserPreferences(
                edition = prefs[UserPreferenceKeys.EDITION]?.let(Edition::fromId) ?: Edition.Modern,
                disabledSources = prefs[UserPreferenceKeys.DISABLED_SOURCES].orEmpty(),
            )
        }

    override suspend fun setEdition(edition: Edition) {
        dataStore.edit { it[UserPreferenceKeys.EDITION] = edition.id }
    }

    override suspend fun updateDisabledSources(transform: (Set<String>) -> Set<String>) {
        dataStore.edit {
            it[UserPreferenceKeys.DISABLED_SOURCES] = transform(it[UserPreferenceKeys.DISABLED_SOURCES].orEmpty())
            it.remove(UserPreferenceKeys.BOOK_PRESET)
        }
    }
}

/** Shared with [DataStoreBookPresetRepository], which changes them together. */
internal object UserPreferenceKeys {
    val EDITION = stringPreferencesKey("edition")
    val DISABLED_SOURCES = stringSetPreferencesKey("disabled_sources")
    val BOOK_PRESET = stringPreferencesKey("book_preset")
}
