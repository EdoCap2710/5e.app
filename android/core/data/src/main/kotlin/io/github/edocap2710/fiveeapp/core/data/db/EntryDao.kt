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

/** Number of visible entries of one kind. */
data class KindCountRow(
    val kind: String,
    val count: Int,
)

/**
 * The reprint display rule of contract §2.6 as a `WHERE` condition on the row alias `e`, for the
 * edition bound to `:edition` (`'2014'` or `'2024'`). An entry is hidden when a newer version of it
 * exists, except that in 2014 mode a 2014 entry stays visible over its 2024 reprint, and a 2024
 * entry with a 2014 original is hidden instead.
 *
 * Every source counts as enabled until the enabled-books setting exists (phase 4); it will add
 * `n.source IN (:sources)` / `o.source IN (:sources)` to the subqueries and a filter on `e.source`.
 */
private const val VISIBLE = """
    NOT EXISTS (
        SELECT 1 FROM reprint r JOIN entry n ON n.pk = r.new_pk
        WHERE r.old_pk = e.pk
          AND (:edition = '2024' OR NOT (e.edition = '2014' AND n.edition = '2024')))
    AND NOT (:edition = '2014' AND e.edition = '2024' AND EXISTS (
        SELECT 1 FROM reprint r JOIN entry o ON o.pk = r.old_pk
        WHERE r.new_pk = e.pk AND o.edition = '2014'))
"""

private const val SUMMARY_COLUMNS = "e.id, e.kind, e.name, e.source, e.subtitle"

/**
 * Read-only queries over `entry`. Every list and search applies the display rule ([VISIBLE]) for
 * the `edition` argument; [getById] does not, so a link to a hidden entry can still be opened.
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

    /** 1 when the entry [pk] is visible in [edition], else 0. */
    @Query("SELECT count(*) FROM entry e WHERE e.pk = :pk AND $VISIBLE")
    suspend fun isVisible(
        pk: Long,
        edition: String,
    ): Int

    /**
     * The visible member of the reprint group of [pk] (its newer and older versions), preferring the
     * newest: fewest further reprints first, then the 2024 edition. `null` when none is visible.
     */
    @Query(
        """
        SELECT e.id FROM entry e
        WHERE e.pk IN (SELECT new_pk FROM reprint WHERE old_pk = :pk
                       UNION SELECT old_pk FROM reprint WHERE new_pk = :pk)
          AND $VISIBLE
        ORDER BY (SELECT count(*) FROM reprint x WHERE x.old_pk = e.pk), e.edition DESC, e.id
        LIMIT 1
        """,
    )
    suspend fun visibleReprintOf(
        pk: Long,
        edition: String,
    ): String?

    /**
     * First page of [kind], ordered by name (case-insensitive) with `id` as the unique tie-break.
     * Continue with [listByKindAfter], passing the last row's name and id: keyset paging stays
     * stable and cheap at any depth, unlike `OFFSET`.
     */
    @Query(
        """
        SELECT $SUMMARY_COLUMNS FROM entry e
        WHERE e.kind = :kind AND $VISIBLE
        ORDER BY e.name COLLATE NOCASE, e.id
        LIMIT :limit
        """,
    )
    suspend fun listByKind(
        kind: String,
        edition: String,
        limit: Int,
    ): List<EntrySummaryRow>

    /** The page of [kind] that follows the row ([afterName], [afterId]); see [listByKind]. */
    @Query(
        """
        SELECT $SUMMARY_COLUMNS FROM entry e
        WHERE e.kind = :kind
          AND (e.name COLLATE NOCASE > :afterName OR (e.name COLLATE NOCASE = :afterName AND e.id > :afterId))
          AND $VISIBLE
        ORDER BY e.name COLLATE NOCASE, e.id
        LIMIT :limit
        """,
    )
    suspend fun listByKindAfter(
        kind: String,
        afterName: String,
        afterId: String,
        edition: String,
        limit: Int,
    ): List<EntrySummaryRow>

    @Query("SELECT e.kind AS kind, count(*) AS count FROM entry e WHERE $VISIBLE GROUP BY e.kind")
    suspend fun countByKind(edition: String): List<KindCountRow>

    /**
     * Name hits of an FTS prefix query (contract §3.3 query 1). [match] looks like
     * `name:fire* name:bol*`; [raw] is the user's text, used to rank exact name matches first.
     */
    @Query(
        """
        SELECT $SUMMARY_COLUMNS
        FROM entry_fts JOIN entry e ON e.pk = entry_fts.rowid
        WHERE entry_fts MATCH :match AND $VISIBLE
        ORDER BY (e.name = :raw COLLATE NOCASE) DESC, length(e.name), e.name
        LIMIT :limit
        """,
    )
    suspend fun searchNames(
        match: String,
        raw: String,
        edition: String,
        limit: Int,
    ): List<EntrySummaryRow>

    /** Hits anywhere in name or body text (contract §3.3 query 2). [match] looks like `fire* bol*`. */
    @Query(
        """
        SELECT $SUMMARY_COLUMNS
        FROM entry_fts JOIN entry e ON e.pk = entry_fts.rowid
        WHERE entry_fts MATCH :match AND $VISIBLE
        ORDER BY e.name
        LIMIT :limit
        """,
    )
    suspend fun searchAnywhere(
        match: String,
        edition: String,
        limit: Int,
    ): List<EntrySummaryRow>

    /** Visible entries whose body or header links to [id] (`link` table), by name. */
    @Query(
        """
        SELECT $SUMMARY_COLUMNS
        FROM link l JOIN entry e ON e.pk = l.from_pk
        WHERE l.to_pk = (SELECT pk FROM entry WHERE id = :id) AND $VISIBLE
        ORDER BY e.name COLLATE NOCASE, e.id
        LIMIT :limit
        """,
    )
    suspend fun referencedBy(
        id: String,
        edition: String,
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
