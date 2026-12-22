package io.github.edocap2710.fiveeapp.core.data.db

import android.content.Context
import androidx.room3.Room
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.repository.RoomEntryRepository
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.EntrySort
import io.github.edocap2710.fiveeapp.core.model.facets.NumRange
import io.github.edocap2710.fiveeapp.core.model.facets.SortKey
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/**
 * The reprint display rule of `docs/data-format.md` §2.6 with the enabled books, and the facet filters
 * of §6.1, run as SQL on a database built from the contract DDL, with the examples the contract gives
 * (Fireball, Aasimar).
 */
@RunWith(AndroidJUnit4::class)
class ReprintDisplayRuleTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var database: FiveeDatabase
    private lateinit var repository: EntryRepository
    private val seedFile: File get() = File(context.cacheDir, "reprint-seed.sqlite")

    @Before
    fun setUp() {
        val seed = seedFile.apply { delete() }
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
                repository.listByKind(Kind.Spell, ContentVisibility(Edition.Modern)).ids(),
            )
            assertEquals(
                listOf("race:aasimar|xphb"),
                repository.listByKind(Kind.Race, ContentVisibility(Edition.Modern)).ids(),
            )
        }

    @Test
    fun classicEditionPrefersTheNewest2014Version() =
        runBlocking {
            assertEquals(
                listOf("spell:fireball|phb", "spell:light|phb"),
                repository.listByKind(Kind.Spell, ContentVisibility(Edition.Classic)).ids(),
            )
            assertEquals(
                listOf("race:aasimar|mpmm"),
                repository.listByKind(Kind.Race, ContentVisibility(Edition.Classic)).ids(),
            )
        }

    @Test
    fun searchAppliesTheRule() =
        runBlocking {
            assertEquals(
                listOf("spell:fireball|xphb"),
                repository.search("fireball", ContentVisibility(Edition.Modern)).all.ids(),
            )
            assertEquals(
                listOf("spell:fireball|phb"),
                repository.search("fireball", ContentVisibility(Edition.Classic)).all.ids(),
            )
        }

    @Test
    fun countsApplyTheRule() =
        runBlocking {
            assertEquals(
                mapOf(Kind.Spell to 2, Kind.Race to 1, Kind.Class to 1, Kind.ClassFeature to 2),
                repository.countByKind(ContentVisibility(Edition.Modern)),
            )
        }

    @Test
    fun linksToHiddenEntriesOpenTheVisibleReprint() =
        runBlocking {
            assertEquals(
                EntryId("spell:fireball|xphb"),
                repository.resolveLink(EntryId("spell:fireball|phb"), ContentVisibility(Edition.Modern)),
            )
            assertEquals(
                EntryId("spell:fireball|phb"),
                repository.resolveLink(EntryId("spell:fireball|xphb"), ContentVisibility(Edition.Classic)),
            )
            assertEquals(
                EntryId("race:aasimar|mpmm"),
                repository.resolveLink(EntryId("race:aasimar|vgm"), ContentVisibility(Edition.Classic)),
            )
            assertEquals(
                EntryId("race:aasimar|xphb"),
                repository.resolveLink(EntryId("race:aasimar|vgm"), ContentVisibility(Edition.Modern)),
            )
        }

    @Test
    fun linksToVisibleOrUnknownEntriesAreUnchanged() =
        runBlocking {
            assertEquals(
                EntryId("spell:light|phb"),
                repository.resolveLink(EntryId("spell:light|phb"), ContentVisibility(Edition.Modern)),
            )
            assertEquals(
                EntryId("spell:nope|phb"),
                repository.resolveLink(EntryId("spell:nope|phb"), ContentVisibility(Edition.Modern)),
            )
        }

    @Test
    fun referencedByListsVisibleLinkingEntries() =
        runBlocking {
            // Both Fireball versions link to Light; only the visible one is listed.
            assertEquals(
                listOf("spell:fireball|xphb"),
                repository.referencedBy(EntryId("spell:light|phb"), ContentVisibility(Edition.Modern)).ids(),
            )
            assertEquals(
                listOf("spell:fireball|phb"),
                repository.referencedBy(EntryId("spell:light|phb"), ContentVisibility(Edition.Classic)).ids(),
            )
        }

    @Test
    fun disabledBooksHideTheirEntriesAndNoLongerHideOlderVersions() =
        runBlocking {
            val noXphb = ContentVisibility(Edition.Modern, setOf("XPHB"))
            assertEquals(
                listOf("spell:fireball|phb", "spell:light|phb"),
                repository.listByKind(Kind.Spell, noXphb).ids(),
            )
            assertEquals(listOf("race:aasimar|mpmm"), repository.listByKind(Kind.Race, noXphb).ids())
            assertEquals(listOf("spell:fireball|phb"), repository.search("fireball", noXphb).all.ids())
            assertEquals(
                mapOf(Kind.Spell to 2, Kind.Race to 1, Kind.Class to 1, Kind.ClassFeature to 1),
                repository.countByKind(noXphb),
            )
        }

    @Test
    fun disablingEveryVersionHidesTheEntry() =
        runBlocking {
            val visibility = ContentVisibility(Edition.Modern, setOf("PHB", "XPHB"))

            assertTrue(repository.listByKind(Kind.Spell, visibility).isEmpty())
            assertEquals(
                mapOf(Kind.Race to 1, Kind.Class to 1, Kind.ClassFeature to 1),
                repository.countByKind(visibility),
            )
        }

    @Test
    fun linksToADisabledBookOpenAnEnabledVersionOrTheOriginal() =
        runBlocking {
            val noXphb = ContentVisibility(Edition.Modern, setOf("XPHB"))
            assertEquals(EntryId("spell:fireball|phb"), repository.resolveLink(EntryId("spell:fireball|xphb"), noXphb))
            val noBooks = ContentVisibility(Edition.Modern, setOf("PHB", "XPHB"))
            assertEquals(EntryId("spell:light|phb"), repository.resolveLink(EntryId("spell:light|phb"), noBooks))
        }

    @Test
    fun searchCanBeRestrictedToKinds() =
        runBlocking {
            val modern = ContentVisibility(Edition.Modern)
            assertEquals(
                listOf("race:aasimar|xphb"),
                repository.search("aasimar", modern, kinds = setOf(Kind.Race)).all.ids(),
            )
            assertTrue(repository.search("aasimar", modern, kinds = setOf(Kind.Spell)).all.isEmpty())
        }

    @Test
    fun facetFiltersCombineValuesAndRangesUnderTheDisplayRule() =
        runBlocking {
            val level3Wizard =
                EntryFilter(values = mapOf("classes" to setOf("wizard")), ranges = mapOf("level" to NumRange(3.0, 3.0)))

            assertEquals(
                listOf("spell:fireball|xphb"),
                repository.listByKind(Kind.Spell, ContentVisibility(Edition.Modern), level3Wizard).ids(),
            )
            assertEquals(
                listOf("spell:fireball|phb"),
                repository.listByKind(Kind.Spell, ContentVisibility(Edition.Classic), level3Wizard).ids(),
            )
            val clericOrBard = EntryFilter(values = mapOf("classes" to setOf("cleric", "bard")))
            assertEquals(
                listOf("spell:light|phb"),
                repository.listByKind(Kind.Spell, ContentVisibility(), clericOrBard).ids(),
            )
        }

    @Test
    fun facetOptionsCountVisibleEntriesIgnoringTheirOwnCondition() =
        runBlocking {
            val filter =
                EntryFilter(values = mapOf("classes" to setOf("wizard")), ranges = mapOf("level" to NumRange(3.0, 3.0)))

            val options =
                repository.facetOptions(Kind.Spell, setOf("classes", "level", "ritual"), ContentVisibility(), filter)

            // Classes are counted among level-3 spells, where only Fireball|XPHB is visible.
            assertEquals(mapOf("wizard" to 1, "sorcerer" to 1), options["classes"]?.associate { it.value to it.count })
            // Levels are counted among wizard spells, without the level range.
            assertEquals(mapOf(0.0 to 1, 3.0 to 1), options["level"]?.associate { it.num to it.count })
            assertNull(options["ritual"])
        }

    @Test
    fun sameNameEntriesAreOneRowWithTheirVersions() =
        runBlocking {
            val modern = ContentVisibility(Edition.Modern)
            val paladin = repository.listByKind(Kind.Class, modern).single()

            assertEquals("class:paladin|xphb", paladin.id.value)
            assertEquals(listOf("XPHB", "WoW"), paladin.sources)
            assertEquals(
                listOf("XPHB", "WoW"),
                repository
                    .search("paladin", modern)
                    .all
                    .single()
                    .sources,
            )
        }

    @Test
    fun featuresOfDifferentClassesStayApart() =
        runBlocking {
            val rows = repository.search("extra attack", ContentVisibility(Edition.Modern)).all.sortedBy { it.subtitle }

            assertEquals(listOf(listOf("XPHB"), listOf("XPHB", "WoW")), rows.map { it.sources })
            assertEquals(listOf("Fighter Feature, Level 5", "Paladin Feature, Level 5"), rows.map { it.subtitle })
            val options = repository.facetOptions(Kind.ClassFeature, setOf("level"), ContentVisibility())
            assertEquals(mapOf(5.0 to 2), options["level"]?.associate { it.num to it.count })
        }

    @Test
    fun versionsListTheVisibleNamesakesAndTheEntryItself() =
        runBlocking {
            val noWow = ContentVisibility(Edition.Modern, setOf("WoW"))

            assertEquals(
                listOf("class:paladin|xphb", "class:paladin|wow"),
                repository.versions(EntryId("class:paladin|wow"), ContentVisibility()).map { it.id.value },
            )
            assertEquals(
                listOf("class:paladin|xphb"),
                repository.versions(EntryId("class:paladin|xphb"), noWow).map { it.id.value },
            )
            assertEquals(
                listOf("class:paladin|xphb", "class:paladin|wow"),
                repository.versions(EntryId("class:paladin|wow"), noWow).map { it.id.value },
            )
            assertTrue(repository.versions(EntryId("class:nope|phb"), noWow).isEmpty())
            // Reprints stay hidden: only the visible Fireball is a version.
            assertEquals(
                listOf("spell:fireball|xphb"),
                repository.versions(EntryId("spell:fireball|xphb"), ContentVisibility()).map { it.id.value },
            )
        }

    @Test
    fun aListCanBeOrderedByANumberOfItsRows() =
        runBlocking {
            val modern = ContentVisibility(Edition.Modern)
            val upwards = repository.listByKind(Kind.Spell, modern, sort = EntrySort(SortKey.Level))
            val downwards =
                repository.listByKind(
                    Kind.Spell,
                    modern,
                    sort = EntrySort(SortKey.Level, descending = true),
                )

            assertEquals(listOf("spell:light|phb", "spell:fireball|xphb"), upwards.ids())
            assertEquals(upwards.reversed().ids(), downwards.ids())
            assertEquals(listOf(0.0, 3.0), upwards.map { it.number("level") })
        }

    @Test
    fun levelsComeFromTheLevelFacet() =
        runBlocking {
            assertEquals(
                mapOf(EntryId("classfeature:extra attack|fighter|xphb|5|xphb") to 5),
                repository.levels(listOf(EntryId("classfeature:extra attack|fighter|xphb|5|xphb"), EntryId("spell:x"))),
            )
            assertEquals(
                listOf("class:paladin|xphb"),
                repository
                    .visibleAmong(
                        listOf(EntryId("class:paladin|xphb"), EntryId("spell:fireball|phb")),
                        ContentVisibility(),
                    ).map { it.id.value },
            )
        }

    @Test
    fun facetQueriesSeekTheFacetTableByKey() {
        val queries =
            listOf(
                ContentQueries.listByKind(
                    "spell",
                    ContentVisibility(),
                    EntryFilter(
                        values = mapOf("classes" to setOf("wizard")),
                        ranges =
                            mapOf("level" to NumRange(1.0, 3.0)),
                    ),
                    sort = EntrySort(SortKey.Level),
                ),
                ContentQueries.facetOptions("spell", setOf("classes", "school"), ContentVisibility(), EntryFilter.None),
            )
        BundledSQLiteDriver().open(seedFile.absolutePath).use { connection ->
            queries.forEach { query ->
                val plan = explain(connection, query)
                val facetSteps =
                    plan.lines().filter {
                        it.contains("entry_facet") || it.contains(" f ") ||
                            it.endsWith(" f")
                    }
                assertTrue(plan, facetSteps.isNotEmpty())
                assertTrue(plan, facetSteps.all { it.startsWith("SEARCH") && it.contains("key=?") })
            }
        }
    }

    private fun explain(
        connection: SQLiteConnection,
        query: SqlQuery,
    ): String =
        connection.prepare("EXPLAIN QUERY PLAN ${query.sql}").use { statement ->
            query.args.forEachIndexed { index, arg ->
                when (arg) {
                    is String -> statement.bindText(index + 1, arg)
                    is Double -> statement.bindDouble(index + 1, arg)
                    is Number -> statement.bindLong(index + 1, arg.toLong())
                }
            }
            buildString {
                while (statement.step()) appendLine(statement.getText(3))
            }
        }

    private fun List<EntrySummary>.ids() = map { it.id.value }

    private fun writeDatabase(file: File) {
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
            ENTRIES.forEach { (pk, id, name, source, edition, subtitle) ->
                val kind = id.substringBefore(':')
                val subtitleSql = subtitle?.let { "'$it'" } ?: "NULL"
                connection.execSQL(
                    "INSERT INTO entry VALUES($pk, '$id', '$kind', '$name', '$source', NULL, '$edition', " +
                        "NULL, $subtitleSql, 0, X'', X'', X'')",
                )
                connection.execSQL("INSERT INTO entry_fts(docid, name, body) VALUES($pk, '$name', '')")
            }
            SOURCES.forEach { (id, group) ->
                connection.execSQL("INSERT INTO source VALUES('$id', '$id', '$id', '2024', NULL, '$group', 0, 1)")
            }
            REPRINTS.forEach { (old, new) -> connection.execSQL("INSERT INTO reprint VALUES($old, $new)") }
            LINKS.forEach { (from, to) -> connection.execSQL("INSERT INTO link VALUES($from, $to)") }
            FACETS.forEach { (pk, key, value, num) ->
                connection.execSQL("INSERT INTO entry_facet VALUES($pk, '$key', '$value', ${num ?: "NULL"})")
            }
        }
    }

    private data class Seed(
        val pk: Int,
        val id: String,
        val name: String,
        val source: String,
        val edition: String,
        val subtitle: String? = null,
    )

    private data class Facet(
        val pk: Int,
        val key: String,
        val value: String,
        val num: Double? = null,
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
                Seed(7, "class:paladin|wow", "Paladin", "WoW", "2024", "Class"),
                Seed(8, "class:paladin|xphb", "Paladin", "XPHB", "2024", "Class"),
                Seed(9, FIGHTER_EXTRA_ATTACK, "Extra Attack", "XPHB", "2024", "Fighter Feature, Level 5"),
                Seed(10, "classfeature:extra attack|paladin|xphb|5|xphb", "Extra Attack", "XPHB", "2024", PALADIN_5),
                Seed(11, "classfeature:extra attack|paladin|wow|5|wow", "Extra Attack", "WoW", "2024", PALADIN_5),
            )

        const val FIGHTER_EXTRA_ATTACK = "classfeature:extra attack|fighter|xphb|5|xphb"
        const val PALADIN_5 = "Paladin Feature, Level 5"

        /** `source` rows (id to group): the core book ranks before the setting. */
        val SOURCES = listOf("XPHB" to "core", "WoW" to "setting")

        /** Transitive closure, as the pipeline stores it. */
        val REPRINTS = listOf(1 to 2, 4 to 5, 4 to 6, 5 to 6)

        val LINKS = listOf(1 to 3, 2 to 3)

        /** `entry_facet` rows; false booleans have no rows. */
        val FACETS =
            listOf(
                Facet(1, "level", "3", 3.0),
                Facet(1, "classes", "wizard"),
                Facet(1, "classes", "sorcerer"),
                Facet(2, "level", "3", 3.0),
                Facet(2, "classes", "wizard"),
                Facet(2, "classes", "sorcerer"),
                Facet(3, "level", "0", 0.0),
                Facet(3, "classes", "wizard"),
                Facet(3, "classes", "cleric"),
                Facet(9, "level", "5", 5.0),
                Facet(10, "level", "5", 5.0),
                Facet(11, "level", "5", 5.0),
            )
    }
}
