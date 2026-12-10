package io.github.edocap2710.fiveeapp.core.data.db

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.repository.RoomEntryRepository
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The reprint display rule of `docs/data-format.md` §2.6, run as SQL on a database built from the
 * contract DDL, with the examples the contract gives (Fireball, Aasimar).
 */
@RunWith(AndroidJUnit4::class)
class ReprintDisplayRuleTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: FiveeDatabase
    private lateinit var repository: EntryRepository

    @Before
    fun setUp() {
        val seed = File(context.cacheDir, "reprint-seed.sqlite").apply { delete() }
        writeDatabase(seed)
        val installed = context.getDatabasePath("reprint-test.sqlite").apply { delete() }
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
    fun modernEditionShowsOnlyTheNewestVersions() =
        runBlocking {
            assertEquals(
                listOf("spell:fireball|xphb", "spell:light|phb"),
                repository.listByKind(Kind.Spell, Edition.Modern).ids(),
            )
            assertEquals(listOf("race:aasimar|xphb"), repository.listByKind(Kind.Race, Edition.Modern).ids())
        }

    @Test
    fun classicEditionPrefersTheNewest2014Version() =
        runBlocking {
            assertEquals(
                listOf("spell:fireball|phb", "spell:light|phb"),
                repository.listByKind(Kind.Spell, Edition.Classic).ids(),
            )
            assertEquals(listOf("race:aasimar|mpmm"), repository.listByKind(Kind.Race, Edition.Classic).ids())
        }

    @Test
    fun searchAppliesTheRule() =
        runBlocking {
            assertEquals(listOf("spell:fireball|xphb"), repository.search("fireball", Edition.Modern).ids())
            assertEquals(listOf("spell:fireball|phb"), repository.search("fireball", Edition.Classic).ids())
        }

    @Test
    fun countsApplyTheRule() =
        runBlocking {
            assertEquals(mapOf(Kind.Spell to 2, Kind.Race to 1), repository.countByKind(Edition.Modern))
        }

    @Test
    fun linksToHiddenEntriesOpenTheVisibleReprint() =
        runBlocking {
            assertEquals(
                EntryId("spell:fireball|xphb"),
                repository.resolveLink(EntryId("spell:fireball|phb"), Edition.Modern),
            )
            assertEquals(
                EntryId("spell:fireball|phb"),
                repository.resolveLink(EntryId("spell:fireball|xphb"), Edition.Classic),
            )
            assertEquals(
                EntryId("race:aasimar|mpmm"),
                repository.resolveLink(EntryId("race:aasimar|vgm"), Edition.Classic),
            )
            assertEquals(
                EntryId("race:aasimar|xphb"),
                repository.resolveLink(EntryId("race:aasimar|vgm"), Edition.Modern),
            )
        }

    @Test
    fun linksToVisibleOrUnknownEntriesAreUnchanged() =
        runBlocking {
            assertEquals(EntryId("spell:light|phb"), repository.resolveLink(EntryId("spell:light|phb"), Edition.Modern))
            assertEquals(EntryId("spell:nope|phb"), repository.resolveLink(EntryId("spell:nope|phb"), Edition.Modern))
        }

    @Test
    fun referencedByListsVisibleLinkingEntries() =
        runBlocking {
            // Both Fireball versions link to Light; only the visible one is listed.
            assertEquals(
                listOf("spell:fireball|xphb"),
                repository.referencedBy(EntryId("spell:light|phb"), Edition.Modern).ids(),
            )
            assertEquals(
                listOf("spell:fireball|phb"),
                repository.referencedBy(EntryId("spell:light|phb"), Edition.Classic).ids(),
            )
        }

    private fun List<EntrySummary>.ids() = map { it.id.value }

    private fun writeDatabase(file: File) {
        val schema =
            InstrumentationRegistry
                .getInstrumentation()
                .context.assets
                .open("contract-schema-v1.sql")
                .bufferedReader()
                .use { it.readText() }
        BundledSQLiteDriver().open(file.absolutePath).use { connection ->
            schema
                .split(";\n")
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .forEach(connection::execSQL)
            ENTRIES.forEach { (pk, id, name, source, edition) ->
                val kind = id.substringBefore(':')
                connection.execSQL(
                    "INSERT INTO entry VALUES($pk, '$id', '$kind', '$name', '$source', NULL, '$edition', " +
                        "NULL, NULL, 0, '{}', '{}', '{\"blocks\":[]}')",
                )
                connection.execSQL("INSERT INTO entry_fts(rowid, name, body_text) VALUES($pk, '$name', '')")
            }
            REPRINTS.forEach { (old, new) -> connection.execSQL("INSERT INTO reprint VALUES($old, $new)") }
            LINKS.forEach { (from, to) -> connection.execSQL("INSERT INTO link VALUES($from, $to)") }
        }
    }

    private data class Seed(
        val pk: Int,
        val id: String,
        val name: String,
        val source: String,
        val edition: String,
    )

    private companion object {
        val ENTRIES =
            listOf(
                Seed(1, "spell:fireball|phb", "Fireball", "PHB", "2014"),
                Seed(2, "spell:fireball|xphb", "Fireball", "XPHB", "2024"),
                Seed(3, "spell:light|phb", "Light", "PHB", "2014"),
                Seed(4, "race:aasimar|vgm", "Aasimar", "VGM", "2014"),
                Seed(5, "race:aasimar|mpmm", "Aasimar", "MPMM", "2014"),
                Seed(6, "race:aasimar|xphb", "Aasimar", "XPHB", "2024"),
            )

        /** Transitive closure, as the pipeline stores it. */
        val REPRINTS = listOf(1 to 2, 4 to 5, 4 to 6, 5 to 6)

        val LINKS = listOf(1 to 3, 2 to 3)
    }
}
