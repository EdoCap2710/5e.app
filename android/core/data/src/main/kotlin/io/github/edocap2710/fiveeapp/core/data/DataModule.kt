package io.github.edocap2710.fiveeapp.core.data

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.preferencesDataStoreFile
import io.github.edocap2710.fiveeapp.core.data.db.ContentDatabase
import io.github.edocap2710.fiveeapp.core.data.db.FiveeDatabaseFactory
import io.github.edocap2710.fiveeapp.core.data.library.LibraryRepository
import io.github.edocap2710.fiveeapp.core.data.library.RoomLibraryRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.DataStoreUserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.repository.RoomEntryRepository
import io.github.edocap2710.fiveeapp.core.data.user.UserDatabase
import io.github.edocap2710.fiveeapp.core.data.user.UserDatabaseFactory
import org.koin.android.ext.koin.androidContext
import org.koin.dsl.module

/**
 * Koin bindings of `:core:data`. The content database is installed and opened lazily, off the main
 * thread, on the first repository call; without a bundled asset the repositories return empty results.
 * The user database (favorites, collections) is a separate file that content updates never touch.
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
        single<UserDatabase> { UserDatabaseFactory.create(androidContext()) }
        single<LibraryRepository> {
            val content = get<ContentDatabase>()
            RoomLibraryRepository(
                dao = get<UserDatabase>().userDao(),
                lookup = { ids -> content.lookupDao()?.summariesByIds(ids).orEmpty() },
            )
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
