package io.github.edocap2710.fiveeapp.core.data.repository

import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind

/**
 * Read access to the content database. All functions are main-safe.
 *
 * Lists and searches apply the reprint display rule (contract §2.6) for the given [Edition], so a
 * reprinted entry appears once. When no content database is installed ([isContentAvailable] is
 * false) every query returns an empty result instead of failing.
 */
interface EntryRepository {
    /** False when the app has no content database (no bundled asset and nothing installed). */
    suspend fun isContentAvailable(): Boolean

    /**
     * Prefix full-text search (contract §3.3): name hits first, then hits anywhere in the text,
     * without duplicates, at most [limit] results. Blank or symbol-only input gives an empty list.
     */
    suspend fun search(
        query: String,
        edition: Edition,
        limit: Int = DEFAULT_PAGE_SIZE,
    ): List<EntrySummary>

    /** The full entry with parsed header, facets and body, or `null` if [id] is not in the database. */
    suspend fun getEntry(id: EntryId): Entry?

    /**
     * The entry to open for a link to [id] (contract §2.6 "Links to hidden entries"): [id] itself
     * when it is visible in [edition], otherwise the visible member of its reprint group, preferring
     * the newest; [id] when none is visible or it is unknown.
     */
    suspend fun resolveLink(
        id: EntryId,
        edition: Edition,
    ): EntryId

    /** Visible entries that link to [id], by name. */
    suspend fun referencedBy(
        id: EntryId,
        edition: Edition,
        limit: Int = DEFAULT_PAGE_SIZE,
    ): List<EntrySummary>

    /**
     * One page of [kind] ordered by name (case-insensitive). Pass the last item of the previous
     * page as [after] to get the next page; `null` starts from the beginning. An empty list marks the end.
     */
    suspend fun listByKind(
        kind: Kind,
        edition: Edition,
        after: EntrySummary? = null,
        limit: Int = DEFAULT_PAGE_SIZE,
    ): List<EntrySummary>

    /** Number of visible entries per kind; kinds without entries are absent. */
    suspend fun countByKind(edition: Edition): Map<Kind, Int>

    companion object {
        const val DEFAULT_PAGE_SIZE = 50
    }
}
