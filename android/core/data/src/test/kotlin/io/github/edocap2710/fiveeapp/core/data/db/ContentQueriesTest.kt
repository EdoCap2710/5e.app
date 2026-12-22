package io.github.edocap2710.fiveeapp.core.data.db

import io.github.edocap2710.fiveeapp.core.data.db.ContentQueries.matches
import io.github.edocap2710.fiveeapp.core.data.db.ContentQueries.visible
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.EntrySort
import io.github.edocap2710.fiveeapp.core.model.facets.NumRange
import io.github.edocap2710.fiveeapp.core.model.facets.SortKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentQueriesTest {
    @Test
    fun modernVisibilityHidesEntriesWithANewerVersion() {
        val query = SqlBuilder().visible(ContentVisibility(Edition.Modern)).build()

        assertEquals(
            "(1 AND NOT EXISTS (SELECT 1 FROM reprint r JOIN entry n ON n.pk = r.new_pk WHERE r.old_pk = e.pk))",
            query.sql,
        )
        assertTrue(query.args.isEmpty())
    }

    @Test
    fun classicVisibilityKeeps2014EntriesOverTheir2024Reprints() {
        val sql = SqlBuilder().visible(ContentVisibility(Edition.Classic)).build().sql

        assertTrue(sql.contains("AND NOT (e.edition = '2014' AND n.edition = '2024')"))
        assertTrue(sql.contains("AND NOT (e.edition = '2024' AND EXISTS (SELECT 1 FROM reprint r JOIN entry o"))
    }

    @Test
    fun disabledSourcesAreExcludedFromTheEntryAndFromBothReprintSides() {
        val query = SqlBuilder().visible(ContentVisibility(Edition.Classic, setOf("XPHB", "MPMM"))).build()

        assertTrue(query.sql.contains("e.source NOT IN (?, ?)"))
        assertTrue(query.sql.contains("n.source NOT IN (?, ?)"))
        assertTrue(query.sql.contains("o.source NOT IN (?, ?)"))
        assertEquals(listOf("MPMM", "XPHB", "MPMM", "XPHB", "MPMM", "XPHB"), query.args)
    }

    @Test
    fun valuesOfOneKeyAreAlternativesAndKeysCombine() {
        val filter =
            EntryFilter(values = mapOf("classes" to setOf("wizard", "sorcerer"), "ritual" to setOf("true")))

        val query = SqlBuilder().matches(filter).build()

        assertEquals(
            " AND EXISTS (SELECT 1 FROM entry_facet f WHERE f.entry_pk = e.pk AND f.key = ? AND f.value IN (?, ?))" +
                " AND EXISTS (SELECT 1 FROM entry_facet f WHERE f.entry_pk = e.pk AND f.key = ? AND f.value IN (?))",
            query.sql,
        )
        assertEquals(listOf("classes", "sorcerer", "wizard", "ritual", "true"), query.args)
    }

    @Test
    fun aFalseBooleanMatchesEntriesWithoutATrueRow() {
        val query = SqlBuilder().matches(EntryFilter(values = mapOf("magic" to setOf("false")))).build()

        assertEquals(
            " AND NOT EXISTS (SELECT 1 FROM entry_facet f WHERE f.entry_pk = e.pk AND f.key = ? AND f.value = ?)",
            query.sql,
        )
        assertEquals(listOf("magic", "true"), query.args)
    }

    @Test
    fun bothBooleansAddNoCondition() {
        assertEquals(
            "",
            SqlBuilder().matches(EntryFilter(values = mapOf("magic" to setOf("true", "false")))).build().sql,
        )
    }

    @Test
    fun rangesBindOnlyTheirClosedEnds() {
        val query =
            SqlBuilder()
                .matches(EntryFilter(ranges = mapOf("crValue" to NumRange(10.0, 15.0), "level" to NumRange(max = 3.0))))
                .build()

        assertTrue(query.sql.contains("f.key = ? AND f.num >= ? AND f.num <= ?)"))
        assertTrue(query.sql.contains("f.key = ? AND f.num <= ?)"))
        assertEquals(listOf("crValue", 10.0, 15.0, "level", 3.0), query.args)
    }

    @Test
    fun everyWordOfTheNameHasToBeInIt() {
        val query = SqlBuilder().matches(EntryFilter(name = " Plate  +1 ")).build()

        assertEquals(" AND instr(lower(e.name), ?) > 0 AND instr(lower(e.name), ?) > 0", query.sql)
        assertEquals(listOf("plate", "+1"), query.args)
    }

    @Test
    fun aSearchByNameGoesFromShortToLongNames() {
        val query =
            ContentQueries.listByKind(
                kind = "item",
                visibility = ContentVisibility(),
                filter = EntryFilter(name = "sword"),
            )

        assertTrue(query.sql.contains("ORDER BY length(e.name), e.name COLLATE NOCASE"))
        assertEquals(query.sql.count { it == '?' }, query.args.size)
        assertEquals(query.sql.count { it == '(' }, query.sql.count { it == ')' })
    }

    @Test
    fun anEmptyFilterAddsNothing() {
        assertEquals("", SqlBuilder().matches(EntryFilter.None).build().sql)
    }

    @Test
    fun aListIsOrderedByNameUnlessANumberIsAskedFor() {
        fun list(sort: EntrySort) =
            ContentQueries.listByKind(
                kind = "spell",
                visibility = ContentVisibility(),
                filter = EntryFilter(values = mapOf("school" to setOf("evocation"))),
                sort = sort,
            )

        val byName = list(EntrySort.ByName)
        assertTrue(byName.sql.startsWith("SELECT e.kind AS kind, e.name AS name, group_concat("))
        assertTrue(byName.sql.contains(" GROUP BY e.kind, e.name COLLATE NOCASE, CASE WHEN e.kind IN"))
        assertTrue(byName.sql.contains(" ORDER BY e.name COLLATE NOCASE, "))
        assertEquals(listOf("spell", "school", "evocation"), byName.args)

        val byLevel = list(EntrySort(SortKey.Level, descending = true))
        assertTrue(byLevel.sql.contains(" IS NULL, min((SELECT s.num FROM entry_facet s"))
        assertTrue(byLevel.sql.contains(" DESC, e.name COLLATE NOCASE, "))
        assertEquals(listOf("spell", "school", "evocation", "level", "level"), byLevel.args)
        assertEquals(byLevel.sql.count { it == '?' }, byLevel.args.size)
    }

    @Test
    fun classesOnlyInDisabledBooksAreNoOptions() {
        fun options(disabled: Set<String>) =
            ContentQueries.facetOptions(
                kind = "spell",
                keys = setOf("classes"),
                visibility = ContentVisibility(disabledSources = disabled),
                filter = EntryFilter.None,
            )

        val query = options(setOf("WoW"))
        assertTrue(query.sql.contains("c.kind = 'class' AND c.source NOT IN (?)"))
        assertTrue(query.sql.contains("c.kind = 'subclass' AND c.source NOT IN (?)"))
        assertEquals(query.sql.count { it == '?' }, query.args.size)
        assertFalse(options(emptySet()).sql.contains("c.kind"))
    }

    @Test
    fun onlySubclassesAndFeaturesMergeOnTheirSubtitleToo() {
        val sql = ContentQueries.countByKind(ContentVisibility()).sql

        assertTrue(
            sql.contains(
                "CASE WHEN e.kind IN ('classfeature', 'subclass', 'subclassfeature')" +
                    " THEN lower(ifnull(e.subtitle, '')) ELSE '' END",
            ),
        )
    }

    @Test
    fun facetOptionsCountTheMergedRowsOfMatchingVisibleEntries() {
        val query =
            ContentQueries.facetOptions(
                kind = "monster",
                keys = setOf("type", "size"),
                visibility = ContentVisibility(disabledSources = setOf("MM")),
                filter = EntryFilter(ranges = mapOf("crValue" to NumRange(10.0, 15.0))),
            )

        assertTrue(query.sql.contains("count(DISTINCT lower(e.name) || char(31) || CASE"))
        assertTrue(
            query.sql.contains(
                "FROM entry_facet f JOIN entry e ON e.pk = f.entry_pk WHERE f.key IN (?, ?) AND e.kind = ?",
            ),
        )
        assertTrue(query.sql.endsWith("GROUP BY f.key, f.value"))
        assertEquals(listOf("size", "type", "monster", "crValue", 10.0, 15.0) + List(4) { "MM" }, query.args)
    }

    @Test
    fun versionsOfKeepTheEntryItselfAndItsVisibleNamesakes() {
        val query = ContentQueries.versionsOf("class:paladin|xphb", ContentVisibility(disabledSources = setOf("WoW")))

        assertTrue(query.sql.contains("JOIN entry e ON e.kind = c.kind AND e.name = c.name COLLATE NOCASE"))
        assertTrue(query.sql.contains("WHERE c.id = ? AND (e.pk = c.pk OR (1 AND e.source NOT IN (?)"))
        assertEquals(listOf("class:paladin|xphb", "WoW", "WoW"), query.args)
    }

    @Test
    fun searchWithoutKindsHasNoKindCondition() {
        val query = ContentQueries.searchAnywhere("fire*", ContentVisibility(), kinds = emptySet(), limit = 10)

        assertFalse(query.sql.contains("AND e.kind IN"))
        assertEquals(listOf("fire*", 10), query.args)
    }

    @Test
    fun placeholderCountMustMatchTheValues() {
        val error = runCatching { SqlBuilder().append("a = ? AND b = ?", "x") }.exceptionOrNull()

        assertTrue(error is IllegalStateException)
    }
}
