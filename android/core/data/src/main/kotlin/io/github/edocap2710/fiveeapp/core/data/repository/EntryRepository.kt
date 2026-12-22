package io.github.edocap2710.fiveeapp.core.data.repository

import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryGroups
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.EntryVersion
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.SourceBook
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.EntrySort
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption

/** What a search found: every merged row is in one of the two lists, best hits first. */
data class SearchHits(
    val byName: List<EntrySummary> = emptyList(),
    /** Rows that have the words only in their text. */
    val inText: List<EntrySummary> = emptyList(),
) {
    val all: List<EntrySummary> get() = byName + inText
}

/**
 * Read access to the content database. All functions are main-safe.
 *
 * Lists, searches and counts apply the reprint display rule (contract §2.6) and the enabled books
 * of the given [ContentVisibility], so a reprinted entry appears once and disabled books never appear.
 * They also merge the remaining same-name entries into one row ([EntryGroups]); the row's
 * [EntrySummary.versions] list them. When no content database is installed ([isContentAvailable] is
 * false) every query returns an empty result instead of failing.
 */
interface EntryRepository {
    /** False when the app has no content database (no bundled asset and nothing installed). */
    suspend fun isContentAvailable(): Boolean

    /**
     * Prefix full-text search (contract §3.3): the entries whose name matches and those that only
     * mention the words in their text, at most [limit] results in all, only of [kinds] unless it is
     * empty. Blank or symbol-only input finds nothing.
     */
    suspend fun search(
        query: String,
        visibility: ContentVisibility,
        kinds: Set<Kind> = emptySet(),
        limit: Int = DEFAULT_LIMIT,
    ): SearchHits

    /** The full entry with parsed header, facets and body, or `null` if [id] is not in the database. */
    suspend fun getEntry(id: EntryId): Entry?

    /**
     * The entry to open for a link to [id] (contract §2.6 "Links to hidden entries"): [id] itself
     * when it is visible under [visibility], otherwise the visible member of its reprint group, preferring
     * the newest; [id] when none is visible or it is unknown.
     */
    suspend fun resolveLink(
        id: EntryId,
        visibility: ContentVisibility,
    ): EntryId

    /** Visible entries that link to [id], by name. */
    suspend fun referencedBy(
        id: EntryId,
        visibility: ContentVisibility,
        limit: Int = DEFAULT_LIMIT,
    ): List<EntrySummary>

    /**
     * Every merged row of [kind] that matches [filter], in the order of [sort]. The whole list at once: the
     * longest (some 5,000 rows) takes the database a fraction of a second.
     */
    suspend fun listByKind(
        kind: Kind,
        visibility: ContentVisibility,
        filter: EntryFilter = EntryFilter.None,
        sort: EntrySort = EntrySort.ByName,
    ): List<EntrySummary>

    /**
     * The values of each facet of [keys] among the visible entries of [kind], with row counts. The
     * counts of a key honour every condition of [filter] except the one on that key, so the options
     * of an active facet stay selectable. Keys without values are absent.
     */
    suspend fun facetOptions(
        kind: Kind,
        keys: Set<String>,
        visibility: ContentVisibility,
        filter: EntryFilter = EntryFilter.None,
    ): Map<String, List<FacetOption>>

    /** Number of merged rows per kind; kinds without visible entries are absent. */
    suspend fun countByKind(visibility: ContentVisibility): Map<Kind, Int>

    /**
     * The versions of the merged row of [id] (contract §2.6 "Merged rows"), in display order
     * ([EntryGroups.rank]): every visible entry of the row, and [id] itself even when it is hidden.
     * Empty when [id] is unknown.
     */
    suspend fun versions(
        id: EntryId,
        visibility: ContentVisibility,
    ): List<EntryVersion>

    /** The merged rows of the visible entries among [ids], by name. */
    suspend fun visibleAmong(
        ids: Collection<EntryId>,
        visibility: ContentVisibility,
    ): List<EntrySummary>

    /** The `level` facet (contract §6.2) of the entries of [ids] that have one. */
    suspend fun levels(ids: Collection<EntryId>): Map<EntryId, Int>

    /** For each subclass of [subclassIds], the levels at which its features come (their `level` facets). */
    suspend fun subclassFeatureLevels(subclassIds: Collection<EntryId>): Map<EntryId, Set<Int>>

    /** Every source book with at least one entry, by name. */
    suspend fun sources(): List<SourceBook>

    companion object {
        const val DEFAULT_LIMIT = 50
    }
}
