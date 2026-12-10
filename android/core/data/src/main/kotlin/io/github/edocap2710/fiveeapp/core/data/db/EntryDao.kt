package io.github.edocap2710.fiveeapp.core.data.db

import androidx.room3.Dao
import androidx.room3.Query

/** List/search projection of `entry`: never loads the JSON columns. */
data class EntrySummaryRow(
    val id: String,
    val kind: String,
    val name: String,
    val source: String,
    val subtitle: String?,
)

/**
 * Read-only queries over `entry`.
 *
 * TODO(phase 4): apply the reprint display rule (contract §2.6) once the edition and enabled-source
 * settings exist; until then lists and search show every entry, reprints included.
 */
@Dao
interface EntryDao {
    @Query("SELECT * FROM entry WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): EntryEntity?

    /**
     * First page of [kind], ordered by name (case-insensitive) with `id` as the unique tie-break.
     * Continue with [listByKindAfter], passing the last row's name and id: keyset paging stays
     * stable and cheap at any depth, unlike `OFFSET`.
     */
    @Query(
        """
        SELECT id, kind, name, source, subtitle FROM entry
        WHERE kind = :kind
        ORDER BY name COLLATE NOCASE, id
        LIMIT :limit
        """,
    )
    suspend fun listByKind(
        kind: String,
        limit: Int,
    ): List<EntrySummaryRow>

    /** The page of [kind] that follows the row ([afterName], [afterId]); see [listByKind]. */
    @Query(
        """
        SELECT id, kind, name, source, subtitle FROM entry
        WHERE kind = :kind
          AND (name COLLATE NOCASE > :afterName OR (name COLLATE NOCASE = :afterName AND id > :afterId))
        ORDER BY name COLLATE NOCASE, id
        LIMIT :limit
        """,
    )
    suspend fun listByKindAfter(
        kind: String,
        afterName: String,
        afterId: String,
        limit: Int,
    ): List<EntrySummaryRow>

    @Query("SELECT count(*) FROM entry WHERE kind = :kind")
    suspend fun countByKind(kind: String): Int

    /**
     * Name hits of an FTS prefix query (contract §3.3 query 1). [match] looks like
     * `name:fire* name:bol*`; [raw] is the user's text, used to rank exact name matches first.
     */
    @Query(
        """
        SELECT e.id, e.kind, e.name, e.source, e.subtitle
        FROM entry_fts JOIN entry e ON e.pk = entry_fts.rowid
        WHERE entry_fts MATCH :match
        ORDER BY (e.name = :raw COLLATE NOCASE) DESC, length(e.name), e.name
        LIMIT :limit
        """,
    )
    suspend fun searchNames(
        match: String,
        raw: String,
        limit: Int,
    ): List<EntrySummaryRow>

    /** Hits anywhere in name or body text (contract §3.3 query 2). [match] looks like `fire* bol*`. */
    @Query(
        """
        SELECT e.id, e.kind, e.name, e.source, e.subtitle
        FROM entry_fts JOIN entry e ON e.pk = entry_fts.rowid
        WHERE entry_fts MATCH :match
        ORDER BY e.name
        LIMIT :limit
        """,
    )
    suspend fun searchAnywhere(
        match: String,
        limit: Int,
    ): List<EntrySummaryRow>
}

/** `meta` and `source` lookups. */
@Dao
interface MetaDao {
    @Query("SELECT value FROM meta WHERE key = :key")
    suspend fun get(key: String): String?

    @Query("SELECT * FROM source ORDER BY name")
    suspend fun sources(): List<SourceEntity>
}
