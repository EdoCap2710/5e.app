package io.github.edocap2710.fiveeapp.feature.browse

import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.UserPreferencesRepository
import io.github.edocap2710.fiveeapp.core.data.repository.EntryRepository
import io.github.edocap2710.fiveeapp.core.data.repository.SearchHits
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.EntryVersion
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.EntrySort
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption
import kotlinx.coroutines.flow.MutableStateFlow

internal class FakePreferences : UserPreferencesRepository {
    override val preferences = MutableStateFlow(UserPreferences())

    override suspend fun setEdition(edition: Edition) {
        preferences.value = preferences.value.copy(edition = edition)
    }

    override suspend fun updateDisabledSources(transform: (Set<String>) -> Set<String>) {
        preferences.value = preferences.value.copy(disabledSources = transform(preferences.value.disabledSources))
    }
}

/**
 * Serves [entries] (already sorted by name) per edition. Disabled
 * sources are left out; a filter keeps the entries whose id is in [matching] for it.
 */
internal class FakeEntryRepository(
    private val entries: Map<Edition, List<EntrySummary>> = emptyMap(),
    private val counts: Map<Edition, Map<Kind, Int>> = emptyMap(),
    private val available: Boolean = true,
    var options: Map<String, List<FacetOption>> = emptyMap(),
    var matching: Map<EntryFilter, Set<EntryId>> = emptyMap(),
) : EntryRepository {
    val sorts = mutableListOf<EntrySort>()
    val filters = mutableListOf<EntryFilter>()
    val facetRequests = mutableListOf<Set<String>>()

    override suspend fun isContentAvailable(): Boolean = available

    override suspend fun search(
        query: String,
        visibility: ContentVisibility,
        kinds: Set<Kind>,
        limit: Int,
    ): SearchHits = SearchHits()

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

    override suspend fun listByKind(
        kind: Kind,
        visibility: ContentVisibility,
        filter: EntryFilter,
        sort: EntrySort,
    ): List<EntrySummary> {
        filters += filter
        sorts += sort
        val rows = visible(kind, visibility, filter)
        val facet = sort.key.facet ?: return rows
        return if (sort.descending) rows.sortedByDescending { it.number(facet) } else rows.sortedBy { it.number(facet) }
    }

    override suspend fun facetOptions(
        kind: Kind,
        keys: Set<String>,
        visibility: ContentVisibility,
        filter: EntryFilter,
    ): Map<String, List<FacetOption>> {
        facetRequests += keys
        return options.filterKeys { it in keys }
    }

    override suspend fun countByKind(visibility: ContentVisibility): Map<Kind, Int> =
        counts[visibility.edition].orEmpty()

    override suspend fun sources(): List<SourceBook> = emptyList()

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

    private fun visible(
        kind: Kind,
        visibility: ContentVisibility,
        filter: EntryFilter,
    ): List<EntrySummary> =
        entries[visibility.edition]
            .orEmpty()
            .filter { it.kind == kind && visibility.isEnabled(it.source) }
            .filter { filter.isEmpty || it.id in matching[filter].orEmpty() }
}

internal fun spell(
    name: String,
    source: String = "XPHB",
    level: Int = 0,
) = EntrySummary(
    id = EntryId("spell:${name.lowercase()}|${source.lowercase()}"),
    kind = Kind.Spell,
    name = name,
    source = source,
    subtitle = null,
    facts = mapOf("level" to listOf("$level")),
)
