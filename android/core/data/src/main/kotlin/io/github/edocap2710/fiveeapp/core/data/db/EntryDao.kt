package io.github.edocap2710.fiveeapp.core.data.db

import androidx.room3.Dao
import androidx.room3.Query
import androidx.room3.RawQuery
import androidx.room3.RoomRawQuery

/** List/search projection of `entry`: never loads the JSON columns. */
data class EntrySummaryRow(
    val id: String,
    val kind: String,
    val name: String,
    val source: String,
    val subtitle: String?,
)

/**
 * One merged row of a list or search (see [ContentQueries]): the kind and name, and every version as
 * `id`, `source`, `edition`, `subtitle`, facts joined by [ContentQueries.FIELD_SEPARATOR], the versions joined
 * by [ContentQueries.VERSION_SEPARATOR] in no particular order.
 */
data class EntryGroupRow(
    val kind: String,
    val name: String,
    val versions: String,
)

/** The `level` facet of an entry, or a level of a subclass's features (see [ContentQueries.levels]). */
data class LevelRow(
    val id: String,
    val num: Double?,
)

/** Number of visible entries of one kind. */
data class KindCountRow(
    val kind: String,
    val count: Int,
)

/** A single `count(*)`. */
data class CountRow(
    val count: Int,
)

/** A single entry id. */
data class IdRow(
    val id: String,
)

/** One value of a facet key with its entry count (see [ContentQueries.facetOptions]). */
data class FacetOptionRow(
    val key: String,
    val value: String,
    val num: Double?,
    val count: Int,
    val entryName: String?,
    val entrySource: String?,
)

/**
 * Read-only queries over `entry`. Lists, searches and counts are built by [ContentQueries], which
 * applies the display rule and the enabled books; [getById] does not, so a link to a hidden entry
 * can still be opened.
 */
@Dao
interface EntryDao {
    @Query("SELECT * FROM entry WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): EntryEntity?

    /** `meta.json_dictionary`: the base64 dictionary of the compressed JSON columns ([JsonColumnCodec]). */
    @Query("SELECT value FROM meta WHERE key = 'json_dictionary'")
    suspend fun jsonDictionary(): String?

    @Query("SELECT pk FROM entry WHERE id = :id LIMIT 1")
    suspend fun pkOf(id: String): Long?

    @RawQuery
    suspend fun groups(query: RoomRawQuery): List<EntryGroupRow>

    @RawQuery
    suspend fun levels(query: RoomRawQuery): List<LevelRow>

    @RawQuery
    suspend fun kindCounts(query: RoomRawQuery): List<KindCountRow>

    @RawQuery
    suspend fun count(query: RoomRawQuery): CountRow

    @RawQuery
    suspend fun ids(query: RoomRawQuery): List<IdRow>

    @RawQuery
    suspend fun facetOptions(query: RoomRawQuery): List<FacetOptionRow>

    @Query("SELECT * FROM source ORDER BY name COLLATE NOCASE")
    suspend fun sources(): List<SourceEntity>

    /** Ids of the sources with at least one entry of the [kinds]. */
    @Query("SELECT DISTINCT source FROM entry WHERE kind IN (:kinds)")
    suspend fun sourcesWithKinds(kinds: List<String>): List<String>
}

/** `meta` lookups. */
@Dao
interface MetaDao {
    @Query("SELECT value FROM meta WHERE key = :key")
    suspend fun get(key: String): String?
}
