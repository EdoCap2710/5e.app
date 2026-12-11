package io.github.edocap2710.fiveeapp.core.data.db

import io.github.edocap2710.fiveeapp.core.data.db.ContentQueries.matches
import io.github.edocap2710.fiveeapp.core.data.db.ContentQueries.visible
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.NumRange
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
    fun anEmptyFilterAddsNothing() {
        assertEquals("", SqlBuilder().matches(EntryFilter.None).build().sql)
    }

    @Test
    fun listByKindPagesAfterTheLastRow() {
        val query =
            ContentQueries.listByKind(
                kind = "spell",
                visibility = ContentVisibility(),
                filter = EntryFilter(values = mapOf("school" to setOf("evocation"))),
                after = "Fireball" to "spell:fireball|xphb",
                limit = 50,
            )

        assertTrue(
            query.sql.startsWith("SELECT e.id, e.kind, e.name, e.source, e.subtitle FROM entry e WHERE e.kind = ?"),
        )
        assertTrue(query.sql.endsWith("ORDER BY e.name COLLATE NOCASE, e.id LIMIT ?"))
        assertEquals(
            listOf("spell", "Fireball", "Fireball", "spell:fireball|xphb", "school", "evocation", 50),
            query.args,
        )
    }

    @Test
    fun facetOptionsGroupTheFacetRowsOfMatchingVisibleEntries() {
        val query =
            ContentQueries.facetOptions(
                kind = "monster",
                keys = setOf("type", "size"),
                visibility = ContentVisibility(disabledSources = setOf("MM")),
                filter = EntryFilter(ranges = mapOf("crValue" to NumRange(10.0, 15.0))),
            )

        assertTrue(
            query.sql.contains("FROM entry_facet f WHERE f.key IN (?, ?) AND f.entry_pk IN (SELECT e.pk FROM entry e"),
        )
        assertTrue(query.sql.endsWith("GROUP BY f.key, f.value"))
        assertEquals(listOf("size", "type", "monster", "crValue", 10.0, 15.0, "MM", "MM"), query.args)
    }

    @Test
    fun searchWithoutKindsHasNoKindCondition() {
        val query = ContentQueries.searchAnywhere("fire*", ContentVisibility(), kinds = emptySet(), limit = 10)

        assertFalse(query.sql.contains("e.kind IN"))
        assertEquals(listOf("fire*", 10), query.args)
    }

    @Test
    fun placeholderCountMustMatchTheValues() {
        val error = runCatching { SqlBuilder().append("a = ? AND b = ?", "x") }.exceptionOrNull()

        assertTrue(error is IllegalStateException)
    }
}
