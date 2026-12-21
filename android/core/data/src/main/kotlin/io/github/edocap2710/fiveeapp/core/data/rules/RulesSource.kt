package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.data.db.ContentDatabase
import io.github.edocap2710.fiveeapp.core.data.db.ContentQueries
import io.github.edocap2710.fiveeapp.core.data.db.JsonColumnCodec
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.rules.RulesHeader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonObject

/** An entry with its rules data (contract §11); [rules] is null when the entry has none. */
data class RulesEntry(
    val id: EntryId,
    val kind: Kind,
    val name: String,
    val source: String,
    val edition: Edition,
    val parentId: EntryId?,
    val rules: JsonObject?,
)

/** What the facets of an item say that its rules do not repeat (contract §11.9). */
data class ItemFacts(
    /** Pounds. */
    val weight: Double = 0.0,
    val requiresAttunement: Boolean = false,
    /** The item type code (contract §6.2): `P` for a potion. */
    val type: String? = null,
    /** A magic item; a silvered or adamantine weapon is none. */
    val magic: Boolean = false,
)

/**
 * What the character rules read from the content database: the rules data of single entries (only their
 * header is decoded, never their body) and the members of pools. All functions are main-safe.
 */
interface RulesSource {
    /** The entries of [ids] that exist, with their rules data. */
    suspend fun entries(ids: Collection<EntryId>): Map<EntryId, RulesEntry>

    /**
     * Every merged row of [kind] matching [filter] under [visibility] (the display rule and the enabled
     * books, contract §2.6), by name; a row's id is its preferred version.
     */
    suspend fun members(
        kind: Kind,
        filter: EntryFilter,
        visibility: ContentVisibility,
    ): List<EntrySummary>

    /** Entries of [kind] that are the parent of a visible entry, such as a species with lineages. */
    suspend fun parents(
        kind: Kind,
        visibility: ContentVisibility,
    ): Set<EntryId>

    /** Titles of the top-level sections of the entry's text, such as a species' traits. */
    suspend fun sectionTitles(id: EntryId): List<String>

    /** The facts of the items of [ids] that exist. */
    suspend fun itemFacts(ids: Collection<EntryId>): Map<EntryId, ItemFacts> = emptyMap()
}

/** [RulesSource] over the Room content database; without a database every result is empty. */
internal class RoomRulesSource(
    private val content: ContentDatabase,
    private val entryRepository: EntryRepository,
) : RulesSource {
    override suspend fun entries(ids: Collection<EntryId>): Map<EntryId, RulesEntry> {
        if (ids.isEmpty()) return emptyMap()
        val database = content.get() ?: return emptyMap()
        val dictionary = database.entryDao().jsonDictionary() ?: return emptyMap()
        val codec = JsonColumnCodec.fromBase64(dictionary)
        val rows =
            ids
                .map { it.value }
                .distinct()
                .chunked(
                    MAX_IDS_PER_QUERY,
                ).flatMap { database.lookupDao().headersByIds(it) }
        return withContext(Dispatchers.Default) {
            rows.associate { row ->
                val header = FiveeJson.decodeFromString(RulesHeader.serializer(), codec.decode(row.header))
                EntryId(row.id) to
                    RulesEntry(
                        id = EntryId(row.id),
                        kind = Kind.fromId(row.kind),
                        name = row.name,
                        source = row.source,
                        edition = Edition.fromId(row.edition),
                        parentId = row.parentId?.let(::EntryId),
                        rules = header.rules,
                    )
            }
        }
    }

    override suspend fun members(
        kind: Kind,
        filter: EntryFilter,
        visibility: ContentVisibility,
    ): List<EntrySummary> {
        val rows = mutableListOf<EntrySummary>()
        while (true) {
            val page = entryRepository.listByKind(kind, visibility, filter, rows.lastOrNull(), PAGE_SIZE)
            rows += page
            if (page.size < PAGE_SIZE) return rows
        }
    }

    override suspend fun parents(
        kind: Kind,
        visibility: ContentVisibility,
    ): Set<EntryId> {
        val dao = content.entryDao() ?: return emptySet()
        return dao
            .ids(
                ContentQueries.parentsOfVisible(kind.id, visibility).toRoomQuery(),
            ).map { EntryId(it.id) }
            .toSet()
    }

    override suspend fun sectionTitles(id: EntryId): List<String> {
        val entry = entryRepository.getEntry(id) ?: return emptyList()
        return entry.body.blocks
            .filterIsInstance<Block.Section>()
            .map {
                it.title
                    .plainText()
                    .trim()
                    .trimEnd('.')
            }.filter { it.isNotEmpty() }
    }

    override suspend fun itemFacts(ids: Collection<EntryId>): Map<EntryId, ItemFacts> {
        if (ids.isEmpty()) return emptyMap()
        val database = content.get() ?: return emptyMap()
        return ids
            .map { it.value }
            .distinct()
            .chunked(MAX_IDS_PER_QUERY)
            .flatMap { database.lookupDao().facetsByIds(it, listOf(WEIGHT, ATTUNEMENT, TYPE, MAGIC, RARITY)) }
            .groupBy { EntryId(it.id) }
            .mapValues { (_, facets) ->
                ItemFacts(
                    weight = facets.firstOrNull { it.facet == WEIGHT }?.num ?: 0.0,
                    requiresAttunement = facets.any { it.facet == ATTUNEMENT },
                    type = facets.firstOrNull { it.facet == TYPE }?.value,
                    // The facet is also set for every made variant of an item, whatever it is made with.
                    magic =
                        facets.any { it.facet == MAGIC } &&
                            facets.none { it.facet == RARITY && it.value == UNKNOWN_RARITY },
                )
            }
    }

    private companion object {
        const val WEIGHT = "weightLb"

        /** A false boolean has no row (contract §6.1). */
        const val ATTUNEMENT = "attunement"
        const val TYPE = "type"
        const val MAGIC = "magic"
        const val RARITY = "rarity"

        /** A magic item of unknown rarity is `unknown (magic)`. */
        const val UNKNOWN_RARITY = "unknown"

        /** Below SQLite's oldest limit of 999 bound parameters. */
        const val MAX_IDS_PER_QUERY = 500
        const val PAGE_SIZE = 500
    }
}
