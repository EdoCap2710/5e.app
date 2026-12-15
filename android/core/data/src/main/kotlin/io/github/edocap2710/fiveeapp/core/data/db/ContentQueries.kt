package io.github.edocap2710.fiveeapp.core.data.db

import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryGroups
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter

/**
 * The SQL of every list, search, count and facet query over the content database. All of them share
 * [visible], the display rule of contract §2.6 with the enabled-books setting, and [matches], the
 * facet filter of contract §6.1; facet SQL lives only here, so a schema change stays local.
 *
 * Lists, searches and counts merge same-name entries into one row ([EntryGroups], contract §2.6
 * "Merged rows"): they group by the merge key and return each row's versions packed in one column
 * ([EntryGroupRow]).
 */
internal object ContentQueries {
    /** Separates the versions of a row in [EntryGroupRow.versions] (SQL `char(30)`). */
    const val VERSION_SEPARATOR = '\u001E'

    /** Separates the fields of one version in [EntryGroupRow.versions] (SQL `char(31)`). */
    const val FIELD_SEPARATOR = '\u001F'

    /** The subtitle part of the merge key on alias [alias]: empty except for [EntryGroups.subtitleKeyedKinds]. */
    private fun subtitleKey(alias: String): String =
        "CASE WHEN $alias.kind IN (" +
            EntryGroups.subtitleKeyedKinds
                .map { "'${it.id}'" }
                .sorted()
                .joinToString() +
            ") THEN lower(ifnull($alias.subtitle, '')) ELSE '' END"

    private val SUBTITLE_KEY = subtitleKey("e")

    /** One merged row per value; ASCII case is ignored, like `COLLATE NOCASE` and SQLite's `lower()`. */
    private val GROUP_KEY = "e.kind, e.name COLLATE NOCASE, $SUBTITLE_KEY"

    /** The columns of [EntryGroupRow]: `id`, `source`, `edition` and `subtitle` of each version. */
    private const val GROUP_COLUMNS =
        "e.kind AS kind, e.name AS name, group_concat(e.id || char(31) || e.source || char(31) || e.edition" +
            " || char(31) || ifnull(e.subtitle, ''), char(30)) AS versions"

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

    /**
     * Appends the facet conditions of [filter] on the row alias `e` (contract §6.1), each prefixed with `AND`.
     * A false boolean has no row, so selecting only [FALSE] matches the entries without a `true` row, and
     * selecting both booleans matches everything.
     */
    fun SqlBuilder.matches(filter: EntryFilter): SqlBuilder {
        // `lower()` only knows ASCII, like the merge key: a name with "É" matches it as written.
        filter.name.lowercase().split(' ').filter { it.isNotEmpty() }.forEach {
            append(" AND instr(lower(e.name), ?) > 0", it)
        }
        filter.values.toSortedMap().forEach { (key, values) ->
            if (values.isEmpty() || (FALSE in values && TRUE in values)) return@forEach
            if (values == setOf(FALSE)) {
                append(
                    " AND NOT EXISTS (SELECT 1 FROM entry_facet f WHERE f.entry_pk = e.pk AND f.key = ? AND f.value = ?)",
                    key,
                    TRUE,
                )
                return@forEach
            }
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
     * One page of the merged rows of [kind] matching [filter], ordered by name (case-insensitive), then
     * by subtitle key. With a name in the filter the shortest names come first: "Longsword" before
     * "+1 Longsword". Keyset paging: pass the last row's name and subtitle as [after].
     */
    fun listByKind(
        kind: String,
        visibility: ContentVisibility,
        filter: EntryFilter,
        after: Pair<String, String?>?,
        limit: Int,
    ): SqlQuery {
        val sql = SqlBuilder().append("SELECT $GROUP_COLUMNS FROM entry e WHERE e.kind = ?", kind)
        val byLength = filter.name.isNotBlank()
        if (after != null) {
            val (name, subtitle) = after
            sql.append(" AND (")
            if (byLength) {
                sql.append("length(e.name) > length(?) OR (length(e.name) = length(?) AND (", name, name)
            }
            sql.append(
                "e.name COLLATE NOCASE > ? OR (e.name COLLATE NOCASE = ? AND $SUBTITLE_KEY > lower(?))",
                name,
                name,
                subtitle.orEmpty(),
            )
            sql.append(if (byLength) ")))" else ")")
        }
        sql.matches(filter).append(" AND ").visible(visibility)
        val order = if (byLength) "length(e.name), " else ""
        return sql
            .append(" GROUP BY $GROUP_KEY ORDER BY ${order}e.name COLLATE NOCASE, $SUBTITLE_KEY LIMIT ?", limit)
            .build()
    }

    /** Number of merged rows of [kind] that match [filter], as one `count` row. */
    fun countMatching(
        kind: String,
        visibility: ContentVisibility,
        filter: EntryFilter,
    ): SqlQuery =
        SqlBuilder()
            .append("SELECT count(*) AS count FROM (SELECT 1 FROM entry e WHERE e.kind = ?", kind)
            .matches(filter)
            .append(" AND ")
            .visible(visibility)
            .append(" GROUP BY $GROUP_KEY)")
            .build()

    /** Merged rows per kind. */
    fun countByKind(visibility: ContentVisibility): SqlQuery =
        SqlBuilder()
            .append("SELECT kind, count(*) AS count FROM (SELECT e.kind AS kind FROM entry e WHERE ")
            .visible(visibility)
            .append(" GROUP BY $GROUP_KEY) GROUP BY kind")
            .build()

    /**
     * Values of the facets [keys] among the visible entries of [kind] matching [filter], with the number
     * of merged rows that have them (contract §6.1 "options for a chip group"). A value that is an entry
     * id also gets that entry's name and source.
     */
    fun facetOptions(
        kind: String,
        keys: Collection<String>,
        visibility: ContentVisibility,
        filter: EntryFilter,
    ): SqlQuery =
        SqlBuilder()
            .append(
                "SELECT f.key AS key, f.value AS value, min(f.num) AS num," +
                    " count(DISTINCT lower(e.name) || char(31) || $SUBTITLE_KEY) AS count," +
                    " CASE WHEN instr(f.value, ':') > 0 THEN (SELECT x.name FROM entry x WHERE x.id = f.value) END" +
                    " AS entryName," +
                    " CASE WHEN instr(f.value, ':') > 0 THEN (SELECT x.source FROM entry x WHERE x.id = f.value) END" +
                    " AS entrySource" +
                    " FROM entry_facet f JOIN entry e ON e.pk = f.entry_pk WHERE f.key IN ",
            ).appendList(keys.sorted())
            .append(" AND e.kind = ?", kind)
            .matches(filter)
            .append(" AND ")
            .visible(visibility)
            .append(" GROUP BY f.key, f.value")
            .build()

    /**
     * Merged rows of the name hits of an FTS prefix query (contract §3.3 query 1), restricted to [kinds]
     * unless empty. [match] looks like `name:fire* name:bol*`; [raw] ranks exact name matches first.
     */
    fun searchNames(
        match: String,
        raw: String,
        visibility: ContentVisibility,
        kinds: Collection<String>,
        limit: Int,
    ): SqlQuery =
        SqlBuilder()
            .append("SELECT $GROUP_COLUMNS FROM entry_fts JOIN entry e ON e.pk = entry_fts.rowid")
            .append(" WHERE entry_fts MATCH ?", match)
            .kinds(kinds)
            .append(" AND ")
            .visible(visibility)
            .append(" GROUP BY $GROUP_KEY")
            .append(" ORDER BY (e.name = ? COLLATE NOCASE) DESC, length(e.name), e.name LIMIT ?", raw, limit)
            .build()

    /** Merged rows of the hits anywhere in name or body text (contract §3.3 query 2). [match] looks like `fire* bol*`. */
    fun searchAnywhere(
        match: String,
        visibility: ContentVisibility,
        kinds: Collection<String>,
        limit: Int,
    ): SqlQuery =
        SqlBuilder()
            .append("SELECT $GROUP_COLUMNS FROM entry_fts JOIN entry e ON e.pk = entry_fts.rowid")
            .append(" WHERE entry_fts MATCH ?", match)
            .kinds(kinds)
            .append(" AND ")
            .visible(visibility)
            .append(" GROUP BY $GROUP_KEY ORDER BY e.name LIMIT ?", limit)
            .build()

    /** Merged rows of the visible entries whose body or header links to [id] (`link` table), by name. */
    fun referencedBy(
        id: String,
        visibility: ContentVisibility,
        limit: Int,
    ): SqlQuery =
        SqlBuilder()
            .append("SELECT $GROUP_COLUMNS FROM link l JOIN entry e ON e.pk = l.from_pk")
            .append(" WHERE l.to_pk = (SELECT pk FROM entry WHERE id = ?) AND ", id)
            .visible(visibility)
            .append(" GROUP BY $GROUP_KEY ORDER BY e.name COLLATE NOCASE, e.kind LIMIT ?", limit)
            .build()

    /** Merged rows of the visible entries among [ids], by name. */
    fun visibleAmong(
        ids: Collection<String>,
        visibility: ContentVisibility,
    ): SqlQuery =
        SqlBuilder()
            .append("SELECT $GROUP_COLUMNS FROM entry e WHERE e.id IN ")
            .appendList(ids.sorted())
            .append(" AND ")
            .visible(visibility)
            .append(" GROUP BY $GROUP_KEY ORDER BY e.name COLLATE NOCASE")
            .build()

    /**
     * The merged row of [id] (same kind, name and subtitle key): [id] itself, visible or not, and every
     * visible entry of its row, as one [EntryGroupRow]; no row when [id] is unknown.
     */
    fun versionsOf(
        id: String,
        visibility: ContentVisibility,
    ): SqlQuery =
        SqlBuilder()
            .append(
                "SELECT $GROUP_COLUMNS FROM entry c JOIN entry e ON e.kind = c.kind" +
                    " AND e.name = c.name COLLATE NOCASE AND $SUBTITLE_KEY = ${subtitleKey("c")}" +
                    " WHERE c.id = ? AND (e.pk = c.pk OR ",
                id,
            ).visible(visibility)
            .append(") GROUP BY c.pk")
            .build()

    /** The `level` facet (contract §6.2) of each entry of [ids] that has one, as [LevelRow]s keyed by entry id. */
    fun levels(ids: Collection<String>): SqlQuery =
        SqlBuilder()
            .append(
                "SELECT e.id AS id, f.num AS num FROM entry e JOIN entry_facet f ON f.key = 'level'" +
                    " AND f.entry_pk = e.pk WHERE e.id IN ",
            ).appendList(ids.sorted())
            .build()

    /** The levels of the features of each subclass of [subclassIds], as [LevelRow]s keyed by subclass id. */
    fun subclassFeatureLevels(subclassIds: Collection<String>): SqlQuery =
        SqlBuilder()
            .append(
                "SELECT DISTINCT e.parent_id AS id, f.num AS num FROM entry e JOIN entry_facet f" +
                    " ON f.key = 'level' AND f.entry_pk = e.pk WHERE e.kind = 'subclassfeature' AND e.parent_id IN ",
            ).appendList(subclassIds.sorted())
            .build()

    /**
     * The ids of the entries that are the parent (contract §2.5) of a visible entry of [kind], as [IdRow]s.
     * Children named "Variant; …" do not count: they are options on top of a parent that is complete alone.
     */
    fun parentsOfVisible(
        kind: String,
        visibility: ContentVisibility,
    ): SqlQuery =
        SqlBuilder()
            .append(
                "SELECT DISTINCT e.parent_id AS id FROM entry e WHERE e.kind = ? AND e.parent_id IS NOT NULL" +
                    " AND e.name NOT LIKE 'Variant;%' AND ",
                kind,
            ).visible(visibility)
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

    private const val TRUE = "true"
    private const val FALSE = "false"

    private fun SqlBuilder.kinds(kinds: Collection<String>): SqlBuilder =
        if (kinds.isEmpty()) this else append(" AND e.kind IN ").appendList(kinds.sorted())
}
