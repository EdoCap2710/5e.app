package io.github.edocap2710.fiveeapp.feature.characters.inventory

import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.EntryVersion
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption

/** The [names] as items of the compendium, in pages; only the name of a filter counts. */
internal class FakeItems(
    names: List<String>,
) : EntryRepository {
    private val items =
        names.map { EntrySummary(EntryId("item:${it.lowercase()}|xphb"), Kind.Item, it, "XPHB", null) }

    /** Every list asked for. */
    val requests = mutableListOf<Pair<EntryFilter, ContentVisibility>>()

    private fun matching(filter: EntryFilter) = items.filter { filter.name.lowercase() in it.name.lowercase() }

    override suspend fun isContentAvailable(): Boolean = true

    override suspend fun listByKind(
        kind: Kind,
        visibility: ContentVisibility,
        filter: EntryFilter,
        after: EntrySummary?,
        limit: Int,
    ): List<EntrySummary> {
        requests += filter to visibility
        val all = matching(filter)
        return all.drop(if (after == null) 0 else all.indexOf(after) + 1).take(limit)
    }

    override suspend fun countMatching(
        kind: Kind,
        visibility: ContentVisibility,
        filter: EntryFilter,
    ): Int = matching(filter).size

    override suspend fun facetOptions(
        kind: Kind,
        keys: Set<String>,
        visibility: ContentVisibility,
        filter: EntryFilter,
    ): Map<String, List<FacetOption>> = keys.associateWith { listOf(FacetOption("true", 1.0, 1)) }

    override suspend fun search(
        query: String,
        visibility: ContentVisibility,
        kinds: Set<Kind>,
        limit: Int,
    ): List<EntrySummary> = emptyList()

    override suspend fun getEntry(id: EntryId): Entry? = null

    override suspend fun resolveLink(
        id: EntryId,
        visibility: ContentVisibility,
    ): EntryId = id

    override suspend fun referencedBy(
        id: EntryId,
        visibility: ContentVisibility,
        limit: Int,
    ): List<EntrySummary> = emptyList()

    override suspend fun countByKind(visibility: ContentVisibility): Map<Kind, Int> = emptyMap()

    override suspend fun versions(
        id: EntryId,
        visibility: ContentVisibility,
    ): List<EntryVersion> = emptyList()

    override suspend fun visibleAmong(
        ids: Collection<EntryId>,
        visibility: ContentVisibility,
    ): List<EntrySummary> = emptyList()

    override suspend fun levels(ids: Collection<EntryId>): Map<EntryId, Int> = emptyMap()

    override suspend fun subclassFeatureLevels(subclassIds: Collection<EntryId>): Map<EntryId, Set<Int>> = emptyMap()

    override suspend fun sources(): List<SourceBook> = emptyList()
}
