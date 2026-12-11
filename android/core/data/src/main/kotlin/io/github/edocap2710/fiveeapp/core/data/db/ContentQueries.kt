package io.github.edocap2710.fiveeapp.core.data.db

import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter

/**
 * The SQL of every list, search, count and facet query over the content database. All of them share
 * [visible], the display rule of contract §2.6 with the enabled-books setting, and [matches], the
 * facet filter of contract §6.1; facet SQL lives only here, so a schema change stays local.
 */
internal object ContentQueries {
    private const val SUMMARY_COLUMNS = "e.id, e.kind, e.name, e.source, e.subtitle"

    /**
     * Appends the display rule (contract §2.6) as a condition on the row alias `e`. `S` (enabled
     * sources) is "every source but [ContentVisibility.disabledSources]": an entry of a disabled
     * source is hidden, and a disabled source does not hide anything through the reprint rule.
     */
    fun SqlBuilder.visible(visibility: ContentVisibility): SqlBuilder {
        val disabled = visibility.disabledSources.sorted()
        append("(1")
        if (disabled.isNotEmpty()) {
            append(" AND e.source NOT IN ").appendList(disabled)
        }
        append(" AND NOT EXISTS (SELECT 1 FROM reprint r JOIN entry n ON n.pk = r.new_pk WHERE r.old_pk = e.pk")
        if (disabled.isNotEmpty()) append(" AND n.source NOT IN ").appendList(disabled)
        if (visibility.edition == Edition.Classic) {
            append(" AND NOT (e.edition = '2014' AND n.edition = '2024')")
        }
        append(")")
        if (visibility.edition == Edition.Classic) {
            append(
                " AND NOT (e.edition = '2024' AND EXISTS (SELECT 1 FROM reprint r JOIN entry o ON o.pk = r.old_pk" +
                    " WHERE r.new_pk = e.pk AND o.edition = '2014'",
            )
            if (disabled.isNotEmpty()) append(" AND o.source NOT IN ").appendList(disabled)
            append("))")
        }
        return append(")")
    }

    /** Appends the facet conditions of [filter] on the row alias `e` (contract §6.1), each prefixed with `AND`. */
    fun SqlBuilder.matches(filter: EntryFilter): SqlBuilder {
        filter.values.toSortedMap().forEach { (key, values) ->
            if (values.isEmpty()) return@forEach
            append(
                " AND EXISTS (SELECT 1 FROM entry_facet f WHERE f.entry_pk = e.pk AND f.key = ? AND f.value IN ",
                key,
            ).appendList(values.sorted())
                .append(")")
        }
        filter.ranges.toSortedMap().forEach { (key, range) ->
            if (range.isUnbounded) return@forEach
            append(" AND EXISTS (SELECT 1 FROM entry_facet f WHERE f.entry_pk = e.pk AND f.key = ?", key)
            range.min?.let { append(" AND f.num >= ?", it) }
            range.max?.let { append(" AND f.num <= ?", it) }
            append(")")
        }
        return this
    }

    /**
     * One page of [kind] matching [filter], ordered by name (case-insensitive) with `id` as the unique
     * tie-break. Keyset paging: pass the last row's name and id as [after].
     */
    fun listByKind(
        kind: String,
        visibility: ContentVisibility,
        filter: EntryFilter,
        after: Pair<String, String>?,
        limit: Int,
    ): SqlQuery {
        val sql = SqlBuilder().append("SELECT $SUMMARY_COLUMNS FROM entry e WHERE e.kind = ?", kind)
        if (after != null) {
            sql.append(
                " AND (e.name COLLATE NOCASE > ? OR (e.name COLLATE NOCASE = ? AND e.id > ?))",
                after.first,
                after.first,
                after.second,
            )
        }
        sql.matches(filter).append(" AND ").visible(visibility)
        return sql.append(" ORDER BY e.name COLLATE NOCASE, e.id LIMIT ?", limit).build()
    }

    /** Number of visible entries of [kind] that match [filter], as one `count` row. */
    fun countMatching(
        kind: String,
        visibility: ContentVisibility,
        filter: EntryFilter,
    ): SqlQuery =
        SqlBuilder()
            .append("SELECT count(*) AS count FROM entry e WHERE e.kind = ?", kind)
            .matches(filter)
            .append(" AND ")
            .visible(visibility)
            .build()

    /** Visible entries per kind. */
    fun countByKind(visibility: ContentVisibility): SqlQuery =
        SqlBuilder()
            .append("SELECT e.kind AS kind, count(*) AS count FROM entry e WHERE ")
            .visible(visibility)
            .append(" GROUP BY e.kind")
            .build()

    /**
     * Values of the facets [keys] among the visible entries of [kind] matching [filter], with their
     * entry counts (contract §6.1 "options for a chip group"). A value that is an entry id also gets
     * that entry's name and source.
     */
    fun facetOptions(
        kind: String,
        keys: Collection<String>,
        visibility: ContentVisibility,
        filter: EntryFilter,
    ): SqlQuery =
        SqlBuilder()
            .append(
                "SELECT f.key AS key, f.value AS value, min(f.num) AS num, count(*) AS count," +
                    " CASE WHEN instr(f.value, ':') > 0 THEN (SELECT x.name FROM entry x WHERE x.id = f.value) END" +
                    " AS entryName," +
                    " CASE WHEN instr(f.value, ':') > 0 THEN (SELECT x.source FROM entry x WHERE x.id = f.value) END" +
                    " AS entrySource" +
                    " FROM entry_facet f WHERE f.key IN ",
            ).appendList(keys.sorted())
            .append(" AND f.entry_pk IN (SELECT e.pk FROM entry e WHERE e.kind = ?", kind)
            .matches(filter)
            .append(" AND ")
            .visible(visibility)
            .append(") GROUP BY f.key, f.value")
            .build()

    /**
     * Name hits of an FTS prefix query (contract §3.3 query 1), restricted to [kinds] unless empty.
     * [match] looks like `name:fire* name:bol*`; [raw] ranks exact name matches first.
     */
    fun searchNames(
        match: String,
        raw: String,
        visibility: ContentVisibility,
        kinds: Collection<String>,
        limit: Int,
    ): SqlQuery =
        SqlBuilder()
            .append("SELECT $SUMMARY_COLUMNS FROM entry_fts JOIN entry e ON e.pk = entry_fts.rowid")
            .append(" WHERE entry_fts MATCH ?", match)
            .kinds(kinds)
            .append(" AND ")
            .visible(visibility)
            .append(" ORDER BY (e.name = ? COLLATE NOCASE) DESC, length(e.name), e.name LIMIT ?", raw, limit)
            .build()

    /** Hits anywhere in name or body text (contract §3.3 query 2). [match] looks like `fire* bol*`. */
    fun searchAnywhere(
        match: String,
        visibility: ContentVisibility,
        kinds: Collection<String>,
        limit: Int,
    ): SqlQuery =
        SqlBuilder()
            .append("SELECT $SUMMARY_COLUMNS FROM entry_fts JOIN entry e ON e.pk = entry_fts.rowid")
            .append(" WHERE entry_fts MATCH ?", match)
            .kinds(kinds)
            .append(" AND ")
            .visible(visibility)
            .append(" ORDER BY e.name LIMIT ?", limit)
            .build()

    /** Visible entries whose body or header links to [id] (`link` table), by name. */
    fun referencedBy(
        id: String,
        visibility: ContentVisibility,
        limit: Int,
    ): SqlQuery =
        SqlBuilder()
            .append("SELECT $SUMMARY_COLUMNS FROM link l JOIN entry e ON e.pk = l.from_pk")
            .append(" WHERE l.to_pk = (SELECT pk FROM entry WHERE id = ?) AND ", id)
            .visible(visibility)
            .append(" ORDER BY e.name COLLATE NOCASE, e.id LIMIT ?", limit)
            .build()

    /** One `count` row: 1 when the entry [pk] is visible, else 0. */
    fun isVisible(
        pk: Long,
        visibility: ContentVisibility,
    ): SqlQuery =
        SqlBuilder()
            .append("SELECT count(*) AS count FROM entry e WHERE e.pk = ? AND ", pk)
            .visible(visibility)
            .build()

    /**
     * The visible member of the reprint group of [pk] (its newer and older versions), preferring the
     * newest: fewest further reprints first, then the 2024 edition. No row when none is visible.
     */
    fun visibleReprintOf(
        pk: Long,
        visibility: ContentVisibility,
    ): SqlQuery =
        SqlBuilder()
            .append(
                "SELECT e.id AS id FROM entry e WHERE e.pk IN (SELECT new_pk FROM reprint WHERE old_pk = ?" +
                    " UNION SELECT old_pk FROM reprint WHERE new_pk = ?) AND ",
                pk,
                pk,
            ).visible(visibility)
            .append(" ORDER BY (SELECT count(*) FROM reprint x WHERE x.old_pk = e.pk), e.edition DESC, e.id LIMIT 1")
            .build()

    private fun SqlBuilder.kinds(kinds: Collection<String>): SqlBuilder =
        if (kinds.isEmpty()) this else append(" AND e.kind IN ").appendList(kinds.sorted())
}
