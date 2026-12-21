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

    /** The compressed header (contract §5) and identity of each entry of [ids], for its `rules` (contract §11). */
    @Query("SELECT id, kind, name, source, edition, parent_id AS parentId, header FROM entry WHERE id IN (:ids)")
    suspend fun headersByIds(ids: List<String>): List<EntryHeaderRow>

    /** The values of the facets [keys] (contract §6.1) of each entry of [ids]. */
    @Query(
        "SELECT e.id AS id, f.key AS facet, f.value AS value, f.num AS num FROM entry e" +
            " JOIN entry_facet f ON f.entry_pk = e.pk WHERE e.id IN (:ids) AND f.key IN (:keys)",
    )
    suspend fun facetsByIds(
        ids: List<String>,
        keys: List<String>,
    ): List<EntryFacetRow>

    /** The compressed header and body of each entry of [ids], for lists that say what their entries do. */
    @Query("SELECT id, kind, header, body FROM entry WHERE id IN (:ids)")
    suspend fun textsByIds(ids: List<String>): List<EntryTextRow>
}

/** One facet value of an entry. */
data class EntryFacetRow(
    val id: String,
    /** The facet key. */
    val facet: String,
    val value: String,
    val num: Double?,
)

/** An entry's identity and compressed header JSON. Not a data class: byte arrays have no value equality. */
class EntryHeaderRow(
    val id: String,
    val kind: String,
    val name: String,
    val source: String,
    val edition: String,
    val parentId: String?,
    val header: ByteArray,
)

/** An entry's compressed header and body JSON. Not a data class: byte arrays have no value equality. */
class EntryTextRow(
    val id: String,
    val kind: String,
    val header: ByteArray,
    val body: ByteArray,
)
