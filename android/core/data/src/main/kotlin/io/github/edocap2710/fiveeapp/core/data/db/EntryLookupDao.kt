package io.github.edocap2710.fiveeapp.core.data.db

import androidx.room3.Dao
import androidx.room3.Query

/**
 * Lookup of entries by their stable id, for user data (favorites, collections) that stores ids.
 * Unlike the list queries it does not apply the reprint display rule: a saved entry is shown
 * whatever the edition setting, as long as the id exists in the installed database.
 */
@Dao
interface EntryLookupDao {
    @Query("SELECT id, kind, name, source, subtitle FROM entry WHERE id IN (:ids)")
    suspend fun summariesByIds(ids: List<String>): List<EntrySummaryRow>
}
