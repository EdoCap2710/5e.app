package io.github.edocap2710.fiveeapp.core.data.repository

import io.github.edocap2710.fiveeapp.core.data.db.EntryDao
import io.github.edocap2710.fiveeapp.core.data.db.EntryEntity
import io.github.edocap2710.fiveeapp.core.data.db.EntrySummaryRow
import io.github.edocap2710.fiveeapp.core.data.search.FtsQuery
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryFlags
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Body
import io.github.edocap2710.fiveeapp.core.model.facets.Facets
import io.github.edocap2710.fiveeapp.core.model.header.Header
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** [EntryRepository] backed by the Room content database. */
internal class RoomEntryRepository(
    private val dao: EntryDao,
    private val parseDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : EntryRepository {
    override suspend fun search(
        query: String,
        limit: Int,
    ): List<EntrySummary> {
        val fts = FtsQuery.parse(query) ?: return emptyList()
        val byName = dao.searchNames(match = fts.name, raw = query.trim(), limit = limit)
        val results = LinkedHashMap<String, EntrySummaryRow>()
        byName.forEach { results[it.id] = it }
        if (results.size < limit) {
            dao.searchAnywhere(match = fts.anywhere, limit = limit).forEach { row ->
                if (results.size < limit) results.putIfAbsent(row.id, row)
            }
        }
        return results.values.map { it.toSummary() }
    }

    override suspend fun getEntry(id: EntryId): Entry? =
        dao.getById(id.value)?.let {
            withContext(parseDispatcher) { it.toEntry() }
        }

    override suspend fun listByKind(
        kind: Kind,
        after: EntrySummary?,
        limit: Int,
    ): List<EntrySummary> {
        val rows =
            if (after == null) {
                dao.listByKind(kind.id, limit)
            } else {
                dao.listByKindAfter(kind.id, afterName = after.name, afterId = after.id.value, limit = limit)
            }
        return rows.map { it.toSummary() }
    }

    override suspend fun countByKind(kind: Kind): Int = dao.countByKind(kind.id)
}

internal fun EntrySummaryRow.toSummary(): EntrySummary =
    EntrySummary(
        id = EntryId(id),
        kind = Kind.fromId(kind),
        name = name,
        source = source,
        subtitle = subtitle,
    )

internal fun EntryEntity.toEntry(): Entry =
    Entry(
        id = EntryId(id),
        kind = Kind.fromId(kind),
        name = name,
        source = source,
        page = page,
        edition = Edition.fromId(edition),
        parentId = parentId?.let(::EntryId),
        subtitle = subtitle,
        flags = EntryFlags(flags),
        header = FiveeJson.decodeFromString(Header.serializer(), header),
        facets = FiveeJson.decodeFromString(Facets.serializer(), facets),
        body = FiveeJson.decodeFromString(Body.serializer(), body),
    )
