package io.github.edocap2710.fiveeapp.core.data.library

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.github.luben.zstd.Zstd
import io.github.edocap2710.fiveeapp.core.data.db.BundledDatabase
import io.github.edocap2710.fiveeapp.core.data.db.FiveeDatabase
import io.github.edocap2710.fiveeapp.core.data.db.InstalledDatabaseInfo
import io.github.edocap2710.fiveeapp.core.data.db.PrepackagedDatabaseInstaller
import io.github.edocap2710.fiveeapp.core.data.db.SCHEMA_VERSION
import io.github.edocap2710.fiveeapp.core.data.update.ZstdDecompressor
import io.github.edocap2710.fiveeapp.core.data.user.UserDatabase
import io.github.edocap2710.fiveeapp.core.model.EntryId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream

/**
 * The user database survives a content update: the content file is replaced by the installer with
 * a newer `build_id`, the user file is untouched, and entries that vanished show as unavailable.
 */
@RunWith(AndroidJUnit4::class)
class ContentUpdateKeepsUserDataTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private val contentFile: File get() = context.getDatabasePath("update-test-5e.sqlite")
    private val userFile: File get() = context.getDatabasePath("update-test-user.sqlite")
    private var content: FiveeDatabase? = null
    private var user: UserDatabase? = null

    private val fireball = EntryId("spell:fireball|xphb")
    private val shield = EntryId("spell:shield|xphb")

    @Before
    fun setUp() {
        listOf(contentFile, userFile).forEach { file ->
            listOf("", "-wal", "-shm", "-journal").forEach { File(file.path + it).delete() }
        }
    }

    @After
    fun tearDown() {
        content?.close()
        user?.close()
    }

    @Test
    fun favoritesAndCollectionsSurviveAndMissingEntriesAreUnavailable() =
        runBlocking {
            install(buildId = 100, ids = listOf("spell:fireball|xphb" to "Fireball", "spell:shield|xphb" to "Shield"))
            var repository = openRepository()
            repository.setFavorite(fireball, true)
            repository.setFavorite(shield, true)
            val collection = repository.createCollection("My warlock")!!
            repository.addToCollection(collection, shield)
            repository.addToCollection(collection, fireball)
            assertEquals(listOf(true, true), repository.favorites().first().map { it.isAvailable })
            closeAll()

            install(buildId = 200, ids = listOf("spell:fireball|xphb" to "Fireball (updated)"))
            repository = openRepository()

            val favorites = repository.favorites().first().associateBy { it.entryId }
            assertEquals("Fireball (updated)", favorites.getValue(fireball).entry?.name)
            assertNull(favorites.getValue(shield).entry)
            val items = repository.collection(collection).first()!!.items
            assertEquals(listOf(shield, fireball), items.map { it.entryId })
            assertEquals(listOf(false, true), items.map { it.isAvailable })
        }

    private fun closeAll() {
        content?.close()
        user?.close()
        content = null
        user = null
    }

    private fun openRepository(): RoomLibraryRepository {
        val contentDb =
            Room
                .databaseBuilder<FiveeDatabase>(context, contentFile.absolutePath)
                .setDriver(BundledSQLiteDriver())
                .build()
        val userDb =
            Room
                .databaseBuilder<UserDatabase>(context, userFile.absolutePath)
                .setDriver(BundledSQLiteDriver())
                .build()
        content = contentDb
        user = userDb
        return RoomLibraryRepository(
            dao = userDb.userDao(),
            lookup = { ids -> contentDb.lookupDao().summariesByIds(ids) },
        )
    }

    /** Installs a content database of [ids] (`id to name`) the way the app does at start-up. */
    private fun install(
        buildId: Long,
        ids: List<Pair<String, String>>,
    ) {
        val seed = File(context.cacheDir, "update-seed-$buildId.sqlite").apply { delete() }
        writeContentDatabase(seed, buildId, ids)
        val bundled =
            object : BundledDatabase {
                override fun buildId(): Long = buildId

                override fun open(): InputStream = ByteArrayInputStream(Zstd.compress(seed.readBytes()))
            }
        val result =
            PrepackagedDatabaseInstaller(
                bundled = bundled,
                decompressor = ZstdDecompressor,
                target = contentFile,
                inspect = ::inspect,
            ).installIfNeeded()
        assertEquals(PrepackagedDatabaseInstaller.Result.Installed, result)
    }

    private fun writeContentDatabase(
        file: File,
        buildId: Long,
        ids: List<Pair<String, String>>,
    ) {
        val schema =
            InstrumentationRegistry
                .getInstrumentation()
                .context.assets
                .open("contract-schema-v$SCHEMA_VERSION.sql")
                .bufferedReader()
                .use { it.readText() }
        BundledSQLiteDriver().open(file.absolutePath).use { connection ->
            schema
                .split(";\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach(connection::execSQL)
            ids.forEachIndexed { index, (id, name) ->
                connection.execSQL(
                    "INSERT INTO entry VALUES(${index + 1}, '$id', 'spell', '$name', 'XPHB', NULL, '2024', " +
                        "NULL, NULL, 0, X'', X'', X'')",
                )
            }
            connection.execSQL("INSERT INTO meta VALUES('build_id', '$buildId')")
        }
    }

    private fun inspect(file: File): InstalledDatabaseInfo? =
        BundledSQLiteDriver().open(file.absolutePath).use { connection ->
            val buildId =
                connection.prepare("SELECT value FROM meta WHERE key = 'build_id'").use { statement ->
                    if (statement.step()) statement.getText(0).toLongOrNull() else null
                }
            InstalledDatabaseInfo(schemaVersion = SCHEMA_VERSION, buildId = buildId)
        }
}
