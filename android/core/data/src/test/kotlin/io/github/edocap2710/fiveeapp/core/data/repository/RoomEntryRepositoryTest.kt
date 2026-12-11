package io.github.edocap2710.fiveeapp.core.data.repository

import io.github.edocap2710.fiveeapp.core.data.db.EntryDao
import io.github.edocap2710.fiveeapp.core.data.db.EntryEntity
import io.github.edocap2710.fiveeapp.core.data.db.EntrySummaryRow
import io.github.edocap2710.fiveeapp.core.data.db.JsonColumnCodec
import io.github.edocap2710.fiveeapp.core.data.db.KindCountRow
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.plainText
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

    @Test
    fun searchPutsNameHitsFirstWithoutDuplicates() =
        runTest {
            dao.nameHits = listOf(row("spell:fireball|xphb"), row("spell:fire bolt|xphb"))
            dao.anywhereHits = listOf(row("spell:fire bolt|xphb"), row("spell:ice knife|xphb"))

            val ids = repository.search("fire", Edition.Modern).map { it.id.value }

            assertEquals(listOf("spell:fireball|xphb", "spell:fire bolt|xphb", "spell:ice knife|xphb"), ids)
        }

    @Test
    fun searchPassesTheFtsQueriesAndTheEdition() =
        runTest {
            repository.search("  Fire bo ", Edition.Classic)

            assertEquals(listOf("name:Fire* name:bo*", "Fire bo", "2014", "Fire* bo*", "2014"), dao.searchCalls)
        }

    @Test
    fun searchStopsAtTheLimit() =
        runTest {
            dao.nameHits = listOf(row("a"), row("b"))
            dao.anywhereHits = listOf(row("c"))

            assertEquals(2, repository.search("x", Edition.Modern, limit = 2).size)
            assertEquals(listOf("name:x*", "x", "2024"), dao.searchCalls)
        }

    @Test
    fun symbolOnlySearchDoesNotQuery() =
        runTest {
            assertTrue(repository.search("\"*", Edition.Modern).isEmpty())
            assertTrue(dao.searchCalls.isEmpty())
        }

    @Test
    fun resolveLinkKeepsVisibleEntries() =
        runTest {
            dao.visible = setOf(7L)

            assertEquals(EntryId("spell:x|phb"), repository.resolveLink(EntryId("spell:x|phb"), Edition.Modern))
        }

    @Test
    fun resolveLinkSwitchesHiddenEntriesToTheirVisibleReprint() =
        runTest {
            dao.reprint = "spell:x|xphb"

            assertEquals(EntryId("spell:x|xphb"), repository.resolveLink(EntryId("spell:x|phb"), Edition.Modern))
        }

    @Test
    fun resolveLinkKeepsHiddenEntriesWithoutAVisibleReprint() =
        runTest {
            assertEquals(EntryId("spell:x|phb"), repository.resolveLink(EntryId("spell:x|phb"), Edition.Modern))
        }

    @Test
    fun countsOfUnknownKindsAreMerged() =
        runTest {
            dao.counts = listOf(KindCountRow("spell", 3), KindCountRow("newkind", 2), KindCountRow("otherkind", 1))

            assertEquals(mapOf(Kind.Spell to 3, Kind.Unknown to 3), repository.countByKind(Edition.Modern))
        }

    @Test
    fun withoutADatabaseEverythingIsEmpty() =
        runTest {
            assertFalse(missing.isContentAvailable())
            assertTrue(missing.search("fire", Edition.Modern).isEmpty())
            assertNull(missing.getEntry(EntryId("spell:x|phb")))
            assertTrue(missing.listByKind(Kind.Spell, Edition.Modern).isEmpty())
            assertTrue(missing.countByKind(Edition.Modern).isEmpty())
            assertEquals(EntryId("spell:x|phb"), missing.resolveLink(EntryId("spell:x|phb"), Edition.Modern))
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
    fun withADatabaseContentIsAvailable() =
        runTest {
            assertTrue(repository.isContentAvailable())
        }

    private companion object {
        val DICTIONARY = """{"blocks":[{"t":"p","c":["""".toByteArray()
    }

    private fun row(id: String) = EntrySummaryRow(id = id, kind = "spell", name = id, source = "XPHB", subtitle = null)

    private class FakeEntryDao : EntryDao {
        var nameHits: List<EntrySummaryRow> = emptyList()
        var anywhereHits: List<EntrySummaryRow> = emptyList()
        var visible: Set<Long> = emptySet()
        var reprint: String? = null
        var counts: List<KindCountRow> = emptyList()
        val searchCalls = mutableListOf<String>()
        var entity: EntryEntity? = null
        var dictionary: String? = null
        var dictionaryReads = 0

        override suspend fun getById(id: String): EntryEntity? = entity

        override suspend fun jsonDictionary(): String? {
            dictionaryReads++
            return dictionary
        }

        override suspend fun pkOf(id: String): Long = 7L

        override suspend fun isVisible(
            pk: Long,
            edition: String,
        ): Int = if (pk in visible) 1 else 0

        override suspend fun visibleReprintOf(
            pk: Long,
            edition: String,
        ): String? = reprint

        override suspend fun listByKind(
            kind: String,
            edition: String,
            limit: Int,
        ): List<EntrySummaryRow> = emptyList()

        override suspend fun listByKindAfter(
            kind: String,
            afterName: String,
            afterId: String,
            edition: String,
            limit: Int,
        ): List<EntrySummaryRow> = emptyList()

        override suspend fun countByKind(edition: String): List<KindCountRow> = counts

        override suspend fun searchNames(
            match: String,
            raw: String,
            edition: String,
            limit: Int,
        ): List<EntrySummaryRow> {
            searchCalls += listOf(match, raw, edition)
            return nameHits.take(limit)
        }

        override suspend fun searchAnywhere(
            match: String,
            edition: String,
            limit: Int,
        ): List<EntrySummaryRow> {
            searchCalls += listOf(match, edition)
            return anywhereHits.take(limit)
        }

        override suspend fun referencedBy(
            id: String,
            edition: String,
            limit: Int,
        ): List<EntrySummaryRow> = emptyList()
    }
}
