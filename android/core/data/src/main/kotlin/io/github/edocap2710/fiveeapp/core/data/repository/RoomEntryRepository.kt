package io.github.edocap2710.fiveeapp.core.data.repository

import io.github.edocap2710.fiveeapp.core.data.db.ContentQueries
import io.github.edocap2710.fiveeapp.core.data.db.EntryDao
import io.github.edocap2710.fiveeapp.core.data.db.EntryEntity
import io.github.edocap2710.fiveeapp.core.data.db.EntryGroupRow
import io.github.edocap2710.fiveeapp.core.data.db.EntrySummaryRow
import io.github.edocap2710.fiveeapp.core.data.db.FacetOptionRow
import io.github.edocap2710.fiveeapp.core.data.db.JsonColumnCodec
import io.github.edocap2710.fiveeapp.core.data.db.SourceEntity
import io.github.edocap2710.fiveeapp.core.data.db.SqlQuery
import io.github.edocap2710.fiveeapp.core.data.search.FtsQuery
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryFlags
import io.github.edocap2710.fiveeapp.core.model.EntryGroups
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.EntryVersion
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.SourceType
import io.github.edocap2710.fiveeapp.core.model.body.Body
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.EntrySort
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

    /** The source books of the database behind the DAO they were read from, by id, to rank versions. */
    @Volatile
    private var sourceBooks: Pair<EntryDao, Map<String, SourceBook>>? = null

    override suspend fun isContentAvailable(): Boolean = dao() != null

    override suspend fun search(
        query: String,
        visibility: ContentVisibility,
        kinds: Set<Kind>,
        limit: Int,
    ): SearchHits {
        val dao = dao() ?: return SearchHits()
        val fts = FtsQuery.parse(query) ?: return SearchHits()
        val kindIds = kinds.map { it.id }
        val edition = visibility.edition
        val byName =
            groups(dao, ContentQueries.searchNames(fts.name, query.trim(), visibility, kindIds, limit), edition)
                .distinctBy { it.mergeKey }
        if (byName.size >= limit) return SearchHits(byName)
        val named = byName.mapTo(mutableSetOf()) { it.mergeKey }
        val anywhere = groups(dao, ContentQueries.searchAnywhere(fts.anywhere, visibility, kindIds, limit), edition)
        return SearchHits(
            byName = byName,
            inText = anywhere.filter { named.add(it.mergeKey) }.take(limit - byName.size),
        )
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

    private suspend fun sourceBooksOf(dao: EntryDao): Map<String, SourceBook> {
        sourceBooks?.let { (owner, books) -> if (owner === dao) return books }
        return dao.sources().associate { it.id to it.toSourceBook() }.also { sourceBooks = dao to it }
    }

    private suspend fun groups(
        dao: EntryDao,
        query: SqlQuery,
        edition: Edition,
    ): List<EntrySummary> = toSummaries(dao, dao.groups(query.toRoomQuery()), edition)

    private suspend fun toSummaries(
        dao: EntryDao,
        rows: Collection<EntryGroupRow>,
        edition: Edition,
    ): List<EntrySummary> {
        if (rows.isEmpty()) return emptyList()
        val books = sourceBooksOf(dao)
        return withContext(parseDispatcher) { rows.mapNotNull { it.toSummary(edition, books) } }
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
    ): List<EntrySummary> {
        val dao = dao() ?: return emptyList()
        return groups(dao, ContentQueries.referencedBy(id.value, visibility, limit), visibility.edition)
    }

    override suspend fun listByKind(
        kind: Kind,
        visibility: ContentVisibility,
        filter: EntryFilter,
        sort: EntrySort,
    ): List<EntrySummary> {
        val dao = dao() ?: return emptyList()
        return groups(dao, ContentQueries.listByKind(kind.id, visibility, filter, sort), visibility.edition)
    }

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

    override suspend fun versions(
        id: EntryId,
        visibility: ContentVisibility,
    ): List<EntryVersion> {
        val dao = dao() ?: return emptyList()
        val row = dao.groups(ContentQueries.versionsOf(id.value, visibility).toRoomQuery()).firstOrNull()
        return row
            ?.let {
                EntryGroups.rank(it.parseVersions().map(ParsedVersion::version), visibility.edition, sourceBooksOf(dao))
            }.orEmpty()
    }

    override suspend fun visibleAmong(
        ids: Collection<EntryId>,
        visibility: ContentVisibility,
    ): List<EntrySummary> {
        val dao = dao() ?: return emptyList()
        if (ids.isEmpty()) return emptyList()
        return groups(dao, ContentQueries.visibleAmong(ids.map { it.value }, visibility), visibility.edition)
    }

    override suspend fun levels(ids: Collection<EntryId>): Map<EntryId, Int> {
        val dao = dao() ?: return emptyMap()
        if (ids.isEmpty()) return emptyMap()
        return dao
            .levels(ContentQueries.levels(ids.map { it.value }).toRoomQuery())
            .mapNotNull { row -> row.num?.let { EntryId(row.id) to it.toInt() } }
            .toMap()
    }

    override suspend fun subclassFeatureLevels(subclassIds: Collection<EntryId>): Map<EntryId, Set<Int>> {
        val dao = dao() ?: return emptyMap()
        if (subclassIds.isEmpty()) return emptyMap()
        return dao
            .levels(ContentQueries.subclassFeatureLevels(subclassIds.map { it.value }).toRoomQuery())
            .filter { it.num != null }
            .groupBy({ EntryId(it.id) }) { checkNotNull(it.num).toInt() }
            .mapValues { (_, levels) -> levels.toSet() }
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

/** A single entry as a list row (saved entries are listed one by one, never merged). */
internal fun EntrySummaryRow.toSummary(): EntrySummary =
    EntrySummary(
        id = EntryId(id),
        kind = Kind.fromId(kind),
        name = name,
        source = source,
        subtitle = subtitle,
    )

/** One version unpacked from [EntryGroupRow.versions], with what the row shows when it is preferred. */
internal data class ParsedVersion(
    val version: EntryVersion,
    val subtitle: String?,
    val facts: Map<String, List<String>>,
)

/** Unpacks [EntryGroupRow.versions]; a malformed version (too few fields) is skipped. */
internal fun EntryGroupRow.parseVersions(): List<ParsedVersion> =
    versions.split(ContentQueries.VERSION_SEPARATOR).mapNotNull { packed ->
        val fields = packed.split(ContentQueries.FIELD_SEPARATOR, limit = VERSION_FIELDS)
        if (fields.size < VERSION_FIELDS) return@mapNotNull null
        val (id, source, edition, subtitle, facts) = fields
        ParsedVersion(
            version = EntryVersion(EntryId(id), source, Edition.fromId(edition)),
            subtitle = subtitle.ifEmpty { null },
            facts = parseFacts(facts),
        )
    }

private fun parseFacts(packed: String): Map<String, List<String>> =
    if (packed.isEmpty()) {
        emptyMap()
    } else {
        packed
            .split(ContentQueries.FACT_SEPARATOR)
            .groupBy({ it.substringBefore('=') }) { it.substringAfter('=') }
    }

private const val VERSION_FIELDS = 5

/** What makes two rows of one search the same merged row (the merge rule of [EntryGroups]). */
private val EntrySummary.mergeKey: Triple<Kind, String, String>
    get() =
        Triple(
            kind,
            name.lowercase(),
            if (kind in EntryGroups.subtitleKeyedKinds) subtitle.orEmpty().lowercase() else "",
        )

/**
 * The list row of a merged group (`null` if no version could be unpacked): the preferred version
 * ([EntryGroups.rank] under [edition]) gives the id, source, subtitle and facts; [EntrySummary.versions]
 * lists every version.
 */
internal fun EntryGroupRow.toSummary(
    edition: Edition,
    sources: Map<String, SourceBook>,
): EntrySummary? {
    val parsed = parseVersions()
    val byId = parsed.associateBy { it.version.id }
    val ranked = EntryGroups.rank(parsed.map { it.version }, edition, sources)
    val preferred = ranked.firstOrNull() ?: return null
    return EntrySummary(
        id = preferred.id,
        kind = Kind.fromId(kind),
        name = name,
        source = preferred.source,
        subtitle = byId[preferred.id]?.subtitle,
        versions = ranked,
        facts = byId[preferred.id]?.facts.orEmpty(),
    )
}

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
