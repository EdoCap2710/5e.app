package io.github.edocap2710.fiveeapp.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import io.github.edocap2710.fiveeapp.core.data.db.ContentDatabase
import io.github.edocap2710.fiveeapp.core.data.db.FiveeDatabaseFactory
import io.github.edocap2710.fiveeapp.core.data.prefs.DataStoreUserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.repository.RoomEntryRepository
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/**
 * Koin bindings of `:core:data`. The content database is installed and opened lazily, off the main
 * thread, on the first repository call; without a bundled asset the repositories return empty results.
 */
val dataModule =
    module {
        single<ContentDatabase> {
            val context = androidContext()
            ContentDatabase { FiveeDatabaseFactory.open(context) }
        }
        single<EntryRepository> {
            val database = get<ContentDatabase>()
            RoomEntryRepository { database.entryDao() }
        }
        single<UserPreferencesRepository> {
            val context = androidContext()
            DataStoreUserPreferencesRepository(
                PreferenceDataStoreFactory.create(
                    produceFile = { context.preferencesDataStoreFile("user_preferences") },
                ),
            )
        }
    }
