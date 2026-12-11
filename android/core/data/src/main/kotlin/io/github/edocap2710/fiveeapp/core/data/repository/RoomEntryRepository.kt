package io.github.edocap2710.fiveeapp.core.data.repository

import io.github.edocap2710.fiveeapp.core.data.db.ContentQueries
import io.github.edocap2710.fiveeapp.core.data.db.EntryDao
import io.github.edocap2710.fiveeapp.core.data.db.EntryEntity
import io.github.edocap2710.fiveeapp.core.data.db.EntrySummaryRow
import io.github.edocap2710.fiveeapp.core.data.db.FacetOptionRow
import io.github.edocap2710.fiveeapp.core.data.db.JsonColumnCodec
import io.github.edocap2710.fiveeapp.core.data.db.SourceEntity
import io.github.edocap2710.fiveeapp.core.data.search.FtsQuery
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryFlags
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.SourceType
import io.github.edocap2710.fiveeapp.core.model.body.Body
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption
import io.github.edocap2710.fiveeapp.core.model.facets.Facets
import io.github.edocap2710.fiveeapp.core.model.header.Header
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [EntryRepository] backed by the Room content database. [dao] returns `null` when no database is
 * installed; every query then has an empty result.
 */
internal class RoomEntryRepository(
    private val parseDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val dao: suspend () -> EntryDao?,
) : EntryRepository {
    /** The codec of the database behind the DAO it was read from; a replaced database gets a new DAO. */
    @Volatile
    private var codec: Pair<EntryDao, JsonColumnCodec>? = null

    override suspend fun isContentAvailable(): Boolean = dao() != null

    override suspend fun search(
        query: String,
        visibility: ContentVisibility,
        kinds: Set<Kind>,
        limit: Int,
    ): List<EntrySummary> {
        val dao = dao() ?: return emptyList()
        val fts = FtsQuery.parse(query) ?: return emptyList()
        val kindIds = kinds.map { it.id }
        val byName =
            dao.summaries(ContentQueries.searchNames(fts.name, query.trim(), visibility, kindIds, limit).toRoomQuery())
        val results = LinkedHashMap<String, EntrySummaryRow>()
        byName.forEach { results[it.id] = it }
        if (results.size < limit) {
            dao
                .summaries(
                    ContentQueries.searchAnywhere(fts.anywhere, visibility, kindIds, limit).toRoomQuery(),
                ).forEach { row ->
                    if (results.size < limit) results.putIfAbsent(row.id, row)
                }
        }
        return results.values.map { it.toSummary() }
    }

    override suspend fun getEntry(id: EntryId): Entry? {
        val dao = dao() ?: return null
        val entity = dao.getById(id.value) ?: return null
        val codec = codecOf(dao)
        return withContext(parseDispatcher) { entity.toEntry(codec) }
    }

    private suspend fun codecOf(dao: EntryDao): JsonColumnCodec {
        codec?.let { (owner, codec) -> if (owner === dao) return codec }
        val dictionary = checkNotNull(dao.jsonDictionary()) { "The content database has no meta.json_dictionary" }
        return JsonColumnCodec.fromBase64(dictionary).also { codec = dao to it }
    }

    override suspend fun resolveLink(
        id: EntryId,
        visibility: ContentVisibility,
    ): EntryId {
        val dao = dao() ?: return id
        val pk = dao.pkOf(id.value) ?: return id
        if (dao.count(ContentQueries.isVisible(pk, visibility).toRoomQuery()).count > 0) return id
        return dao
            .ids(
                ContentQueries.visibleReprintOf(pk, visibility).toRoomQuery(),
            ).firstOrNull()
            ?.let { EntryId(it.id) }
            ?: id
    }

    override suspend fun referencedBy(
        id: EntryId,
        visibility: ContentVisibility,
        limit: Int,
    ): List<EntrySummary> =
        dao()
            ?.summaries(ContentQueries.referencedBy(id.value, visibility, limit).toRoomQuery())
            ?.map { it.toSummary() }
            .orEmpty()

    override suspend fun listByKind(
        kind: Kind,
        visibility: ContentVisibility,
        filter: EntryFilter,
        after: EntrySummary?,
        limit: Int,
    ): List<EntrySummary> {
        val dao = dao() ?: return emptyList()
        val query = ContentQueries.listByKind(kind.id, visibility, filter, after?.let { it.name to it.id.value }, limit)
        return dao.summaries(query.toRoomQuery()).map { it.toSummary() }
    }

    override suspend fun countMatching(
        kind: Kind,
        visibility: ContentVisibility,
        filter: EntryFilter,
    ): Int = dao()?.count(ContentQueries.countMatching(kind.id, visibility, filter).toRoomQuery())?.count ?: 0

    override suspend fun facetOptions(
        kind: Kind,
        keys: Set<String>,
        visibility: ContentVisibility,
        filter: EntryFilter,
    ): Map<String, List<FacetOption>> {
        val dao = dao() ?: return emptyMap()
        if (keys.isEmpty()) return emptyMap()
        // Keys without a condition share one query under the whole filter; an active key is counted
        // without its own condition, so its other values keep their counts.
        val active = keys.intersect(filter.activeKeys)
        val rows = mutableListOf<FacetOptionRow>()
        val inactive = keys - active
        if (inactive.isNotEmpty()) {
            rows += dao.facetOptions(ContentQueries.facetOptions(kind.id, inactive, visibility, filter).toRoomQuery())
        }
        active.forEach { key ->
            rows +=
                dao.facetOptions(
                    ContentQueries.facetOptions(kind.id, setOf(key), visibility, filter.without(key)).toRoomQuery(),
                )
        }
        return rows.groupBy({ it.key }) { row ->
            FacetOption(
                value = row.value,
                num = row.num,
                count = row.count,
                entryName = row.entryName,
                entrySource = row.entrySource,
            )
        }
    }

    override suspend fun countByKind(visibility: ContentVisibility): Map<Kind, Int> {
        val rows = dao()?.kindCounts(ContentQueries.countByKind(visibility).toRoomQuery()).orEmpty()
        // Kinds unknown to this app version all map to Kind.Unknown: add their counts up.
        return rows.groupingBy { Kind.fromId(it.kind) }.fold(0) { total, row -> total + row.count }
    }

    override suspend fun sources(): List<SourceBook> = dao()?.sources().orEmpty().map { it.toSourceBook() }
}

internal fun SourceEntity.toSourceBook(): SourceBook =
    SourceBook(
        id = id,
        name = name,
        abbreviation = abbreviation,
        edition = Edition.fromId(edition),
        published = published,
        type = SourceType.of(groupName, isAdventure != 0),
        entryCount = entryCount,
    )

internal fun EntrySummaryRow.toSummary(): EntrySummary =
    EntrySummary(
        id = EntryId(id),
        kind = Kind.fromId(kind),
        name = name,
        source = source,
        subtitle = subtitle,
    )

internal fun EntryEntity.toEntry(codec: JsonColumnCodec): Entry =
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
        header = FiveeJson.decodeFromString(Header.serializer(), codec.decode(header)),
        facets = FiveeJson.decodeFromString(Facets.serializer(), codec.decode(facets)),
        body = FiveeJson.decodeFromString(Body.serializer(), codec.decode(body)),
    )
