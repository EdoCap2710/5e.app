package io.github.edocap2710.fiveeapp.core.data.user

import android.content.Context
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL

/** Schema version of the user database; bump it together with a [Migration] in [USER_MIGRATIONS]. */
const val USER_SCHEMA_VERSION = 3

/**
 * The user's own data: favorites, collections and characters. A normal Room database created on first use,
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
        CharacterEntity::class,
        CharacterPortraitEntity::class,
    ],
    version = USER_SCHEMA_VERSION,
    exportSchema = true,
)
abstract class UserDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao

    abstract fun characterDao(): CharacterDao
}

/** Version 2 adds the characters. */
internal val MIGRATION_1_2: Migration =
    object : Migration(1, 2) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `character` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL," +
                    " `name` TEXT NOT NULL, `document` TEXT NOT NULL, `created_at` INTEGER NOT NULL," +
                    " `updated_at` INTEGER NOT NULL)",
            )
        }
    }

/** Version 3 adds the portraits of the characters. */
internal val MIGRATION_2_3: Migration =
    object : Migration(2, 3) {
        override suspend fun migrate(connection: SQLiteConnection) {
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `character_portrait` (`character_id` INTEGER NOT NULL," +
                    " `image` BLOB NOT NULL, `changed_at` INTEGER NOT NULL, PRIMARY KEY(`character_id`)," +
                    " FOREIGN KEY(`character_id`) REFERENCES `character`(`id`)" +
                    " ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
        }
    }

/** Migrations of the user database, oldest first. */
internal val USER_MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3)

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
