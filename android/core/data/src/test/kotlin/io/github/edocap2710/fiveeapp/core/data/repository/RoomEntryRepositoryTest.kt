package io.github.edocap2710.fiveeapp.core.data.repository

import androidx.room3.RoomRawQuery
import io.github.edocap2710.fiveeapp.core.data.db.CountRow
import io.github.edocap2710.fiveeapp.core.data.db.EntryDao
import io.github.edocap2710.fiveeapp.core.data.db.EntryEntity
import io.github.edocap2710.fiveeapp.core.data.db.EntryGroupRow
import io.github.edocap2710.fiveeapp.core.data.db.FacetOptionRow
import io.github.edocap2710.fiveeapp.core.data.db.IdRow
import io.github.edocap2710.fiveeapp.core.data.db.JsonColumnCodec
import io.github.edocap2710.fiveeapp.core.data.db.KindCountRow
import io.github.edocap2710.fiveeapp.core.data.db.LevelRow
import io.github.edocap2710.fiveeapp.core.data.db.RecordingStatement
import io.github.edocap2710.fiveeapp.core.data.db.SourceEntity
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.SourceType
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class RoomEntryRepositoryTest {
    private val dao = FakeEntryDao()
    private val repository = RoomEntryRepository { dao }
    private val missing = RoomEntryRepository { null }
    private val modern = ContentVisibility(Edition.Modern)

    @Test
    fun searchKeepsNameHitsApartFromTextHitsWithoutDuplicates() =
        runTest {
            dao.nameHits = listOf(row("spell:fireball|xphb"), row("spell:fire bolt|xphb"))
            dao.anywhereHits = listOf(row("spell:fire bolt|xphb"), row("spell:ice knife|xphb"))

            val hits = repository.search("fire", modern)

            assertEquals(listOf("spell:fireball|xphb", "spell:fire bolt|xphb"), hits.byName.map { it.id.value })
            assertEquals(listOf("spell:ice knife|xphb"), hits.inText.map { it.id.value })
        }

    @Test
    fun searchBindsTheFtsQueriesAndTheKinds() =
        runTest {
            repository.search("  Fire bo ", modern, kinds = setOf(Kind.Spell))

            assertEquals(2, dao.queries.size)
            assertEquals(listOf("name:Fire* name:bo*", "spell", "Fire bo", 50L), dao.queries[0].args)
            assertEquals(listOf("Fire* bo*", "spell", 50L), dao.queries[1].args)
        }

    @Test
    fun searchStopsAtTheLimit() =
        runTest {
            dao.nameHits = listOf(row("a"), row("b"))
            dao.anywhereHits = listOf(row("c"))

            assertEquals(2, repository.search("x", modern, limit = 2).all.size)
            assertEquals(1, dao.queries.size)
        }

    @Test
    fun symbolOnlySearchDoesNotQuery() =
        runTest {
            assertTrue(repository.search("\"*", modern).all.isEmpty())
            assertTrue(dao.queries.isEmpty())
        }

    @Test
    fun resolveLinkKeepsVisibleEntries() =
        runTest {
            dao.visible = true

            assertEquals(EntryId("spell:x|phb"), repository.resolveLink(EntryId("spell:x|phb"), modern))
        }

    @Test
    fun resolveLinkSwitchesHiddenEntriesToTheirVisibleReprint() =
        runTest {
            dao.reprint = "spell:x|xphb"

            assertEquals(EntryId("spell:x|xphb"), repository.resolveLink(EntryId("spell:x|phb"), modern))
        }

    @Test
    fun resolveLinkKeepsHiddenEntriesWithoutAVisibleReprint() =
        runTest {
            assertEquals(EntryId("spell:x|phb"), repository.resolveLink(EntryId("spell:x|phb"), modern))
        }

    @Test
    fun countsOfUnknownKindsAreMerged() =
        runTest {
            dao.counts = listOf(KindCountRow("spell", 3), KindCountRow("newkind", 2), KindCountRow("otherkind", 1))

            assertEquals(mapOf(Kind.Spell to 3, Kind.Unknown to 3), repository.countByKind(modern))
        }

    @Test
    fun facetOptionsCountInactiveKeysTogetherAndActiveKeysWithoutTheirOwnCondition() =
        runTest {
            dao.options =
                listOf(
                    FacetOptionRow("school", "evocation", null, 4, null, null),
                    FacetOptionRow("level", "3", 3.0, 2, null, null),
                )
            val filter = EntryFilter(values = mapOf("school" to setOf("evocation")))

            val options = repository.facetOptions(Kind.Spell, setOf("school", "level"), modern, filter)

            // One query for "level" under the whole filter, one for "school" without its own condition.
            assertEquals(2, dao.queries.size)
            assertTrue(dao.queries[0].sql.contains("f.key IN (?)") && "level" in dao.queries[0].args)
            assertTrue("evocation" in dao.queries[0].args)
            assertFalse("evocation" in dao.queries[1].args)
            assertEquals(listOf(FacetOption("evocation", null, 4)), options["school"])
        }

    @Test
    fun sourcesMapGroupsToTypes() =
        runTest {
            dao.sourceRows =
                listOf(
                    SourceEntity("XPHB", "Player's Handbook (2024)", "PHB'24", "2024", "2024-09-17", "core", 0, 1777),
                    SourceEntity("HotB", "Heroes of the Borderlands", "HotB", "2024", null, "supplement", 1, 13),
                )

            val books = repository.sources()

            assertEquals(listOf(SourceType.Core, SourceType.Adventure), books.map { it.type })
            assertEquals(Edition.Modern, books.first().edition)
        }

    @Test
    fun withoutADatabaseEverythingIsEmpty() =
        runTest {
            assertFalse(missing.isContentAvailable())
            assertTrue(missing.search("fire", modern).all.isEmpty())
            assertNull(missing.getEntry(EntryId("spell:x|phb")))
            assertTrue(missing.listByKind(Kind.Spell, modern).isEmpty())
            assertTrue(missing.facetOptions(Kind.Spell, setOf("level"), modern).isEmpty())
            assertTrue(missing.countByKind(modern).isEmpty())
            assertTrue(missing.sources().isEmpty())
            assertEquals(EntryId("spell:x|phb"), missing.resolveLink(EntryId("spell:x|phb"), modern))
        }

    @Test
    fun getEntryDecodesTheCompressedJsonColumns() =
        runTest {
            val codec = JsonColumnCodec(DICTIONARY)
            dao.dictionary = Base64.getEncoder().encodeToString(DICTIONARY)
            dao.entity =
                EntryEntity(
                    pk = 1,
                    id = "spell:fireball|xphb",
                    kind = "spell",
                    name = "Fireball",
                    source = "XPHB",
                    page = 241,
                    edition = "2024",
                    parentId = null,
                    subtitle = "Level 3 Evocation",
                    flags = 0,
                    header = codec.encode("""{"subtitle":["Level 3 Evocation"]}"""),
                    facets = codec.encode("""{"level":3}"""),
                    body = codec.encode("""{"blocks":[{"t":"p","c":["A bright streak."]}]}"""),
                )

            val entry = repository.getEntry(EntryId("spell:fireball|xphb"))

            assertEquals("Level 3 Evocation", entry?.header?.subtitle?.plainText())
            assertEquals(3.0, entry?.facets?.number("level"))
            assertEquals(1, entry?.body?.blocks?.size)
            assertEquals(1, dao.dictionaryReads)
            repository.getEntry(EntryId("spell:fireball|xphb"))
            assertEquals("the dictionary is read once per database", 1, dao.dictionaryReads)
        }

    @Test
    fun aMergedRowShowsItsPreferredVersionAndListsThemAll() =
        runTest {
            dao.sourceRows = listOf(XPHB, WOW)
            dao.groupRows =
                listOf(
                    EntryGroupRow(
                        kind = "class",
                        name = "Paladin",
                        versions =
                            listOf(
                                version("class:paladin|wow", "WoW", "2024", "WoW Class"),
                                version("class:paladin|xphb", "XPHB", "2024", "Class"),
                            ).joinToString("\u001E"),
                    ),
                )

            val row = repository.listByKind(Kind.Class, modern).single()

            assertEquals(EntryId("class:paladin|xphb"), row.id)
            assertEquals("XPHB", row.source)
            assertEquals("Class", row.subtitle)
            assertEquals(listOf("XPHB", "WoW"), row.sources)
            assertEquals(1, dao.sourceReads)
            repository.listByKind(Kind.Class, modern)
            assertEquals("the sources are read once per database", 1, dao.sourceReads)
        }

    @Test
    fun aSingleEntryRowHasOneVersion() =
        runTest {
            dao.groupRows = listOf(row("spell:light|xphb"))

            val row = repository.listByKind(Kind.Spell, modern).single()

            assertEquals(listOf(EntryId("spell:light|xphb")), row.versions.map { it.id })
            assertEquals(listOf("XPHB"), row.sources)
        }

    @Test
    fun aRowHasTheFactsOfItsPreferredVersion() =
        runTest {
            dao.sourceRows = listOf(XPHB, WOW)
            dao.groupRows =
                listOf(
                    EntryGroupRow(
                        "spell",
                        "Fireball",
                        listOf(
                            version("spell:fireball|wow", "WoW", "2024", facts = "level=9"),
                            version(
                                "spell:fireball|xphb",
                                "XPHB",
                                "2024",
                                facts = "castingTime=action\u001DcastingTime=bonus\u001Dlevel=3",
                            ),
                        ).joinToString("\u001E"),
                    ),
                )

            val row = repository.listByKind(Kind.Spell, modern).single()

            assertEquals(mapOf("castingTime" to listOf("action", "bonus"), "level" to listOf("3")), row.facts)
            assertEquals(3.0, row.number("level"))
            assertNull(row.number("crValue"))
        }

    @Test
    fun searchKeepsFeaturesOfDifferentClassesApart() =
        runTest {
            fun feature(
                id: String,
                subtitle: String,
            ) = EntryGroupRow("classfeature", "Extra Attack", version(id, "XPHB", "2024", subtitle))
            dao.nameHits =
                listOf(
                    feature("classfeature:extra attack|fighter|xphb|5|xphb", "Fighter Feature, Level 5"),
                    feature("classfeature:extra attack|paladin|xphb|5|xphb", "Paladin Feature, Level 5"),
                )
            dao.anywhereHits =
                listOf(feature("classfeature:extra attack|fighter|xphb|5|xphb", "Fighter Feature, Level 5"))

            assertEquals(2, repository.search("extra attack", modern).all.size)
        }

    @Test
    fun versionsAreRankedCoreBooksFirst() =
        runTest {
            dao.sourceRows = listOf(XPHB, WOW)
            dao.groupRows =
                listOf(
                    EntryGroupRow(
                        "class",
                        "Paladin",
                        listOf(
                            version("class:paladin|wow", "WoW", "2024"),
                            version("class:paladin|xphb", "XPHB", "2024"),
                        ).joinToString("\u001E"),
                    ),
                )

            val versions = repository.versions(EntryId("class:paladin|wow"), modern)

            assertEquals(listOf("class:paladin|xphb", "class:paladin|wow"), versions.map { it.id.value })
            assertEquals(Edition.Modern, versions.first().edition)
        }

    @Test
    fun levelsMapIdsToTheirLevelFacet() =
        runTest {
            dao.levelRows = listOf(LevelRow("classfeature:a|x|y|3|y", 3.0), LevelRow("classfeature:b|x|y|1|y", null))

            assertEquals(
                mapOf(EntryId("classfeature:a|x|y|3|y") to 3),
                repository.levels(listOf(EntryId("classfeature:a|x|y|3|y"), EntryId("classfeature:b|x|y|1|y"))),
            )
        }

    @Test
    fun subclassFeatureLevelsAreGroupedBySubclass() =
        runTest {
            dao.levelRows =
                listOf(LevelRow("subclass:a", 3.0), LevelRow("subclass:a", 7.0), LevelRow("subclass:b", 3.0))

            assertEquals(
                mapOf(EntryId("subclass:a") to setOf(3, 7), EntryId("subclass:b") to setOf(3)),
                repository.subclassFeatureLevels(listOf(EntryId("subclass:a"), EntryId("subclass:b"))),
            )
            assertTrue(missing.subclassFeatureLevels(listOf(EntryId("subclass:a"))).isEmpty())
        }

    @Test
    fun withADatabaseContentIsAvailable() =
        runTest {
            assertTrue(repository.isContentAvailable())
        }

    private companion object {
        val XPHB = SourceEntity("XPHB", "Player's Handbook (2024)", "PHB'24", "2024", "2024-09-17", "core", 0, 1777)
        val WOW = SourceEntity("WoW", "World of Warcraft", "WoW", "2024", "2025-11-11", "setting", 0, 400)
        val DICTIONARY = """{"blocks":[{"t":"p","c":["""".toByteArray()
    }

    private fun row(id: String) = EntryGroupRow(kind = "spell", name = id, versions = version(id, "XPHB", "2024"))

    private fun version(
        id: String,
        source: String,
        edition: String,
        subtitle: String = "",
        facts: String = "",
    ) = listOf(id, source, edition, subtitle, facts).joinToString("")

    /** A raw query as the fake DAO received it: its SQL and its bound values in order. */
    private data class Received(
        val sql: String,
        val args: List<Any?>,
    )

    private class FakeEntryDao : EntryDao {
        var nameHits: List<EntryGroupRow> = emptyList()
        var anywhereHits: List<EntryGroupRow> = emptyList()
        var groupRows: List<EntryGroupRow> = emptyList()
        var levelRows: List<LevelRow> = emptyList()
        var visible = false
        var reprint: String? = null
        var counts: List<KindCountRow> = emptyList()
        var entity: EntryEntity? = null
        var dictionary: String? = null
        var dictionaryReads = 0
        var options: List<FacetOptionRow> = emptyList()
        var sourceRows: List<SourceEntity> = emptyList()
        var sourceReads = 0
        val queries = mutableListOf<Received>()

        override suspend fun getById(id: String): EntryEntity? = entity

        override suspend fun jsonDictionary(): String? {
            dictionaryReads++
            return dictionary
        }

        override suspend fun pkOf(id: String): Long = 7L

        override suspend fun groups(query: RoomRawQuery): List<EntryGroupRow> {
            val received = record(query)
            return when {
                "length(e.name)" in received.sql -> nameHits
                "entry_fts" in received.sql -> anywhereHits
                else -> groupRows
            }
        }

        override suspend fun levels(query: RoomRawQuery): List<LevelRow> = levelRows.also { record(query) }

        override suspend fun kindCounts(query: RoomRawQuery): List<KindCountRow> = counts.also { record(query) }

        override suspend fun count(query: RoomRawQuery): CountRow =
            CountRow(if (visible) 1 else 0).also { record(query) }

        override suspend fun ids(query: RoomRawQuery): List<IdRow> =
            listOfNotNull(reprint?.let(::IdRow)).also { record(query) }

        override suspend fun facetOptions(query: RoomRawQuery): List<FacetOptionRow> {
            val received = record(query)
            return options.filter { it.key == received.args.first() }
        }

        override suspend fun sources(): List<SourceEntity> {
            sourceReads++
            return sourceRows
        }

        override suspend fun sourcesWithKinds(kinds: List<String>): List<String> = emptyList()

        private fun record(query: RoomRawQuery): Received =
            Received(query.sql, RecordingStatement.bind(query)).also {
                queries +=
                    it
            }
    }
}
