package io.github.edocap2710.fiveeapp.core.data.user

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.driver.bundled.BundledSQLiteDriver

/** Schema version of the user database; bump it together with a [Migration] in [USER_MIGRATIONS]. */
const val USER_SCHEMA_VERSION = 1

/**
 * The user's own data: favorites and collections. A normal Room database created on first use,
 * separate from the prepackaged content database so that replacing the latter on a content update
 * never touches it (docs/PROJECT.md §5.3).
 *
 * Schema changes must ship a [Migration]: the factory never falls back to destructive migration,
 * because the data cannot be rebuilt from anything.
 */
@Database(
    entities = [
        FavoriteEntity::class,
        CollectionEntity::class,
        CollectionItemEntity::class,
    ],
    version = USER_SCHEMA_VERSION,
    exportSchema = true,
)
abstract class UserDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
}

/** Migrations of the user database, oldest first. Empty while the schema is at version 1. */
internal val USER_MIGRATIONS: Array<Migration> = emptyArray()

/** Creates the [UserDatabase]. */
object UserDatabaseFactory {
    /** File name of the user database inside the app's database directory. */
    const val DATABASE_NAME = "user.sqlite"

    /** Room opens the file lazily on the first query, so this is cheap and main-safe. */
    fun create(context: Context): UserDatabase {
        val appContext = context.applicationContext
        return Room
            .databaseBuilder<UserDatabase>(
                context = appContext,
                name = appContext.getDatabasePath(DATABASE_NAME).absolutePath,
            ).setDriver(BundledSQLiteDriver())
            .addMigrations(*USER_MIGRATIONS)
            .build()
    }
}
