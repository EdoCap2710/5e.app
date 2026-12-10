package io.github.edocap2710.fiveeapp.core.data.repository

import io.github.edocap2710.fiveeapp.core.model.Entry
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.Kind

/** Read access to the content database. All functions are main-safe. */
interface EntryRepository {
    /**
     * Prefix full-text search (contract §3.3): name hits first, then hits anywhere in the text,
     * without duplicates, at most [limit] results. Blank or symbol-only input gives an empty list.
     */
    suspend fun search(
        query: String,
        limit: Int = DEFAULT_PAGE_SIZE,
    ): List<EntrySummary>

    /** The full entry with parsed header, facets and body, or `null` if [id] is not in the database. */
    suspend fun getEntry(id: EntryId): Entry?

    /**
     * One page of [kind] ordered by name (case-insensitive). Pass the last item of the previous
     * page as [after] to get the next page; `null` starts from the beginning. An empty list marks the end.
     */
    suspend fun listByKind(
        kind: Kind,
        after: EntrySummary? = null,
        limit: Int = DEFAULT_PAGE_SIZE,
    ): List<EntrySummary>

    suspend fun countByKind(kind: Kind): Int

    companion object {
        const val DEFAULT_PAGE_SIZE = 50
    }
}
