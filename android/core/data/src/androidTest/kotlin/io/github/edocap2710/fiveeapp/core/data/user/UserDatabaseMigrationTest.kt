package io.github.edocap2710.fiveeapp.core.data.user

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * A user database of schema 1 (favorites and collections, as written by app 1.1) opened by the current
 * schema: the migrations keep the user's data and add the characters, and Room accepts the result.
 */
@RunWith(AndroidJUnit4::class)
class UserDatabaseMigrationTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val file: File get() = context.getDatabasePath("user-migration-test.sqlite")

    @Before
    fun writeVersion1() {
        file.delete()
        file.parentFile?.mkdirs()
        BundledSQLiteDriver().open(file.absolutePath).use { connection ->
            // createSql of schemas/…UserDatabase/1.json.
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `favorite` (`entry_id` TEXT NOT NULL, `added_at` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`entry_id`))",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `collection` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                    "`name` TEXT NOT NULL, `position` INTEGER NOT NULL, `created_at` INTEGER NOT NULL, " +
                    "`updated_at` INTEGER NOT NULL)",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS `collection_item` (`collection_id` INTEGER NOT NULL, " +
                    "`entry_id` TEXT NOT NULL, `position` INTEGER NOT NULL, `note` TEXT, " +
                    "`added_at` INTEGER NOT NULL, " +
                    "PRIMARY KEY(`collection_id`, `entry_id`), FOREIGN KEY(`collection_id`) REFERENCES " +
                    "`collection`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            )
            connection.execSQL(
                "CREATE INDEX IF NOT EXISTS `index_collection_item_entry_id` ON `collection_item` (`entry_id`)",
            )
            connection.execSQL(
                "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
            )
            connection.execSQL(
                "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '$VERSION_1_IDENTITY_HASH')",
            )
            connection.execSQL("INSERT INTO favorite VALUES ('spell:fireball|xphb', 5)")
            connection.execSQL("PRAGMA user_version = 1")
        }
    }

    @After
    fun deleteFile() {
        file.delete()
    }

    @Test
    fun migratingToTheCurrentSchemaKeepsFavoritesAndAddsCharacters() =
        runBlocking {
            val database =
                Room
                    .databaseBuilder<UserDatabase>(context, file.absolutePath)
                    .setDriver(BundledSQLiteDriver())
                    .addMigrations(*USER_MIGRATIONS)
                    .build()
            try {
                val favorites = database.userDao().observeFavorites().first()
                assertEquals(listOf("spell:fireball|xphb"), favorites.map { it.entryId })
                val character = CharacterEntity(name = "Elminster", document = "{}", createdAt = 1, updatedAt = 1)
                val id = database.characterDao().insert(character)
                assertEquals("Elminster", database.characterDao().get(id)?.name)
            } finally {
                database.close()
            }
        }

    /** A database of 1.2, with a character: it stays as it was and can take a portrait, which goes with it. */
    @Test
    fun migratingFromVersion2KeepsTheCharactersAndAddsPortraits() =
        runBlocking {
            BundledSQLiteDriver().open(file.absolutePath).use { connection ->
                MIGRATION_1_2.migrate(connection)
                connection.execSQL("UPDATE room_master_table SET identity_hash = '$VERSION_2_IDENTITY_HASH'")
                connection.execSQL("INSERT INTO character VALUES (7, 'Nim', '{\"edition\":\"2014\"}', 1, 2)")
                connection.execSQL("PRAGMA user_version = 2")
            }
            val database =
                Room
                    .databaseBuilder<UserDatabase>(context, file.absolutePath)
                    .setDriver(BundledSQLiteDriver())
                    .addMigrations(*USER_MIGRATIONS)
                    .build()
            try {
                val dao = database.characterDao()
                assertEquals(CharacterEntity(7, "Nim", "{\"edition\":\"2014\"}", 1, 2), dao.get(7))
                dao.insertPortrait(CharacterPortraitEntity(7, byteArrayOf(1, 2), changedAt = 3))
                assertEquals(listOf(CharacterPortraitRow(7, 3)), dao.observePortraits().first())
                dao.delete(7)
                assertNull(dao.portrait(7))
            } finally {
                database.close()
            }
        }

    private companion object {
        /** `identityHash` of schemas/…UserDatabase/1.json. */
        const val VERSION_1_IDENTITY_HASH = "0d797fd9f4e078d5bed604c45c12a754"

        /** `identityHash` of schemas/…UserDatabase/2.json. */
        const val VERSION_2_IDENTITY_HASH = "91dbb2b24c9a8dfd0671b24f2a4a7e33"
    }
}
