package io.github.edocap2710.fiveeapp.core.data.db

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.repository.RoomEntryRepository
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Block
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.Base64

/**
 * Builds a database with the exact DDL of `docs/data-format.md` §3.2 (the asset
 * `contract-schema-v2.sql`, as the pipeline writes it), opens it through Room's prepackaged-database
 * path and exercises the DAO queries. Room refuses the file when entities and DDL disagree, so this
 * test is the app-side proof that the contract and the Room entities match.
 */
@RunWith(AndroidJUnit4::class)
class PrepackagedDatabaseContractTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: FiveeDatabase
    private lateinit var repository: EntryRepository

    @Before
    fun setUp() {
        val seed = File(context.cacheDir, "contract-seed.sqlite").apply { delete() }
        writeContractDatabase(seed)
        val installed = context.getDatabasePath("contract-test.sqlite").apply { delete() }
        database =
            Room
                .databaseBuilder<FiveeDatabase>(context, installed.absolutePath)
                .createFromFile(seed)
                .setDriver(BundledSQLiteDriver())
                .build()
        repository = RoomEntryRepository { database.entryDao() }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun roomAcceptsTheContractSchema() =
        runBlocking {
            assertEquals("v-test", database.metaDao().get("data_version"))
            assertEquals(1, database.entryDao().sources().size)
        }

    @Test
    fun getEntryParsesHeaderFacetsAndBody() =
        runBlocking {
            val entry = repository.getEntry(EntryId("spell:fireball|xphb"))

            assertNotNull(entry)
            assertEquals(Kind.Spell, entry?.kind)
            assertEquals(Edition.Modern, entry?.edition)
            assertEquals(3.0, entry?.facets?.number("level"))
            assertEquals(1, entry?.header?.fields?.size)
            assertTrue(entry?.body?.blocks?.single() is Block.Paragraph)
        }

    @Test
    fun getEntryOfUnknownIdIsNull() =
        runBlocking {
            assertNull(repository.getEntry(EntryId("spell:nope|xphb")))
        }

    @Test
    fun searchRanksNameMatchesBeforeBodyMatches() =
        runBlocking {
            val results = repository.search("fire", ContentVisibility(Edition.Modern))

            assertEquals(
                listOf("spell:fireball|xphb", "spell:fire bolt|xphb", "spell:ice knife|xphb"),
                results.map { it.id.value },
            )
        }

    @Test
    fun searchSupportsMultiplePrefixTokens() =
        runBlocking {
            assertEquals(
                listOf("spell:fire bolt|xphb"),
                repository.search("fire bo", ContentVisibility(Edition.Modern)).map { it.id.value },
            )
        }

    @Test
    fun searchFoldsDiacritics() =
        runBlocking {
            assertEquals(
                listOf("monster:syluné's viper|xmm"),
                repository.search("sylune", ContentVisibility(Edition.Modern)).map { it.id.value },
            )
        }

    @Test
    fun searchOfSymbolsIsEmpty() =
        runBlocking {
            assertTrue(repository.search("\"-*\"", ContentVisibility(Edition.Modern)).isEmpty())
        }

    @Test
    fun listByKindPagesInCaseInsensitiveNameOrder() =
        runBlocking {
            val first = repository.listByKind(Kind.Spell, ContentVisibility(Edition.Modern), limit = 2)
            val second =
                repository.listByKind(
                    Kind.Spell,
                    ContentVisibility(Edition.Modern),
                    after = first.last(),
                    limit = 2,
                )
            val third =
                repository.listByKind(
                    Kind.Spell,
                    ContentVisibility(Edition.Modern),
                    after = second.last(),
                    limit = 2,
                )

            assertEquals(listOf("Fire Bolt", "Fireball"), first.map { it.name })
            assertEquals(listOf("Ice Knife", "light"), second.map { it.name })
            assertTrue(third.isEmpty())
            assertEquals(4, repository.countByKind(ContentVisibility(Edition.Modern))[Kind.Spell])
        }

    private fun writeContractDatabase(file: File) {
        val schema =
            InstrumentationRegistry
                .getInstrumentation()
                .context.assets
                .open("contract-schema-v$SCHEMA_VERSION.sql")
                .bufferedReader()
                .use { it.readText() }
        val codec = JsonColumnCodec(DICTIONARY)
        BundledSQLiteDriver().open(file.absolutePath).use { connection ->
            schema
                .split(";\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach(connection::execSQL)
            ENTRIES.forEachIndexed { index, e ->
                val pk = index + 1L
                connection
                    .prepare(
                        "INSERT INTO entry VALUES(?, ?, ?, ?, ?, NULL, ?, NULL, NULL, 0, ?, ?, ?)",
                    ).use { statement ->
                        statement.bindLong(1, pk)
                        listOf(e.id, e.kind, e.name, e.source, e.edition).forEachIndexed { i, text ->
                            statement.bindText(i + 2, text)
                        }
                        statement.bindBlob(7, codec.encode(e.header))
                        statement.bindBlob(8, codec.encode(e.facets))
                        statement.bindBlob(9, codec.encode(BODY))
                        statement.step()
                    }
                // External content: the index is built from these texts, not from `entry`.
                connection.execSQL(
                    "INSERT INTO entry_fts(docid, name, body) VALUES($pk, ${q(e.ftsName)}, ${q(e.text)})",
                )
            }
            connection.execSQL(
                "INSERT INTO source VALUES('XPHB', 'Player''s Handbook (2024)', 'PHB''24', '2024', '2024-09-17', 'core', 0, 4)",
            )
            connection.execSQL("INSERT INTO meta VALUES('data_version', 'v-test')")
            val dictionary = Base64.getEncoder().encodeToString(DICTIONARY)
            connection.execSQL("INSERT INTO meta VALUES('${JsonColumnCodec.META_KEY}', '$dictionary')")
        }
    }

    private class Seed(
        val id: String,
        val kind: String,
        val name: String,
        val text: String,
        /** `entry_fts.name`: the display name plus aliases separated by a newline (contract §3.3). */
        val ftsName: String = name,
        val edition: String = "2024",
        val source: String = "XPHB",
        val header: String = "{}",
        val facets: String = "{}",
    )

    private companion object {
        const val BODY = """{"blocks":[{"t":"p","c":["Some text."]}]}"""

        /** Any bytes are a valid preset dictionary; JSON-like ones also shorten the values. */
        val DICTIONARY = """{"fields":[{"k":"time","v":["Action"]}],"blocks":[{"t":"p","c":["""".toByteArray()

        fun q(value: String): String = "'" + value.replace("'", "''") + "'"

        val ENTRIES =
            listOf(
                Seed(
                    id = "spell:fireball|xphb",
                    kind = "spell",
                    name = "Fireball",
                    text = "A bright streak flashes and blossoms into an explosion of flame.",
                    header = """{"fields":[{"k":"time","v":["Action"]}]}""",
                    facets = """{"level":3,"school":"evocation"}""",
                ),
                Seed(
                    "spell:fire bolt|xphb",
                    "spell",
                    "Fire Bolt",
                    "You hurl a mote of fire.",
                    ftsName = "Fire Bolt\nFirebolt",
                ),
                Seed("spell:ice knife|xphb", "spell", "Ice Knife", "The shard explodes; fire resistance halves it."),
                Seed("spell:light|xphb", "spell", "light", "A glowing object."),
                Seed("monster:syluné's viper|xmm", "monster", "Syluné's Viper", "A venomous serpent."),
            )
    }
}
