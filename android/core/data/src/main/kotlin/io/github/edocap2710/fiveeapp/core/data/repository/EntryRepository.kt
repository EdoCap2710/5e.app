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
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption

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
     * Prefix full-text search (contract §3.3): name hits first, then hits anywhere in the text,
     * without duplicates, at most [limit] results, only of [kinds] unless it is empty. Blank or
     * symbol-only input gives an empty list.
     */
    suspend fun search(
        query: String,
        visibility: ContentVisibility,
        kinds: Set<Kind> = emptySet(),
        limit: Int = DEFAULT_PAGE_SIZE,
    ): List<EntrySummary>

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
        limit: Int = DEFAULT_PAGE_SIZE,
    ): List<EntrySummary>

    /**
     * One page of the merged rows of [kind] that match [filter], ordered by name (case-insensitive). Pass
     * the last item of the previous page as [after] to get the next page; `null` starts from the
     * beginning. An empty list marks the end.
     */
    suspend fun listByKind(
        kind: Kind,
        visibility: ContentVisibility,
        filter: EntryFilter = EntryFilter.None,
        after: EntrySummary? = null,
        limit: Int = DEFAULT_PAGE_SIZE,
    ): List<EntrySummary>

    /** Number of merged rows of [kind] that match [filter]. */
    suspend fun countMatching(
        kind: Kind,
        visibility: ContentVisibility,
        filter: EntryFilter = EntryFilter.None,
    ): Int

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
        const val DEFAULT_PAGE_SIZE = 50
    }
}
