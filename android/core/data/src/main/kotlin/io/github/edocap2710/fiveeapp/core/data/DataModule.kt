package io.github.edocap2710.fiveeapp.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import io.github.edocap2710.fiveeapp.core.data.db.EntryDao
import io.github.edocap2710.fiveeapp.core.data.db.FiveeDatabase
import io.github.edocap2710.fiveeapp.core.data.db.FiveeDatabaseFactory
import io.github.edocap2710.fiveeapp.core.data.prefs.DataStoreUserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.repository.RoomEntryRepository
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/**
 * Koin bindings of `:core:data`. The database is created lazily on first injection, so the app
 * starts even when the prepackaged asset is missing.
 */
val dataModule =
    module {
        single<FiveeDatabase> { FiveeDatabaseFactory.create(androidContext()) }
        single<EntryDao> { get<FiveeDatabase>().entryDao() }
        single<EntryRepository> { RoomEntryRepository(get()) }
        single<UserPreferencesRepository> {
            val context = androidContext()
            DataStoreUserPreferencesRepository(
                PreferenceDataStoreFactory.create(
                    produceFile = { context.preferencesDataStoreFile("user_preferences") },
                ),
            )
        }
    }
