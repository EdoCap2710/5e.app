package io.github.edocap2710.fiveeapp.feature.browse.filter

import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import io.github.edocap2710.fiveeapp.core.model.facets.FacetOption
import io.github.edocap2710.fiveeapp.core.model.facets.NumRange
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FacetOptionsTest {
    private val crStops = listOf(0.0, 0.125, 0.25, 0.5, 1.0, 10.0, 15.0, 30.0)

    @Test
    fun listedOrderComesFirstThenTheRestByLabel() {
        val spec = FacetSpec("size", FacetType.Values, order = listOf("small", "medium", "large"))
        val options = listOf("large", "zzz", "small", "aaa", "medium").map { FacetOption(it, null, 1) }

        assertEquals(listOf("small", "medium", "large", "aaa", "zzz"), options.sortedFor(spec).map { it.value })
    }

    @Test
    fun numbersSortNumerically() {
        val spec = FacetSpec("hitDie", FacetType.Values)
        val options = listOf(12.0, 6.0, 10.0, 8.0).map { FacetOption(it.toInt().toString(), it, 1) }

        assertEquals(listOf("6", "8", "10", "12"), options.sortedFor(spec).map { it.value })
    }

    @Test
    fun entryReferencesSortByEntryName() {
        val spec = FacetSpec("subclasses", FacetType.Values)
        val options =
            listOf(
                FacetOption("subclass:z|wizard|xphb|xphb", null, 1, entryName = "Abjurer"),
                FacetOption("subclass:a|wizard|xphb|xphb", null, 1, entryName = "Evoker"),
            )

        assertEquals(listOf("Abjurer", "Evoker"), options.sortedFor(spec).map { it.entryName })
    }

    @Test
    fun flagsKeepOnlyTheirTrueOption() {
        val spec = FacetSpec("ritual", FacetType.Flag)

        val sorted = listOf(FacetOption("false", 0.0, 9), FacetOption("true", 1.0, 2)).sortedFor(spec)

        assertEquals(listOf("true"), sorted.map { it.value })
    }

    @Test
    fun rangePositionsOfAnOpenRangeCoverEveryStop() {
        assertEquals(0..7, rangePositions(null, crStops))
        assertEquals(5..6, rangePositions(NumRange(10.0, 15.0), crStops))
        assertEquals(0..3, rangePositions(NumRange(max = 0.5), crStops))
    }

    @Test
    fun aBoundBetweenStopsSnapsInsideTheRange() {
        assertEquals(5..6, rangePositions(NumRange(2.0, 20.0), crStops))
    }

    @Test
    fun rangeEndsOnTheOuterStopsStayOpen() {
        assertEquals(NumRange(10.0, 15.0), rangeOf(5..6, crStops))
        assertEquals(NumRange(max = 1.0), rangeOf(0..4, crStops))
        assertEquals(NumRange(min = 15.0), rangeOf(6..7, crStops))
        assertNull(rangeOf(0..7, crStops))
    }

    @Test
    fun numbersAreFormattedLikeTheBooks() {
        assertEquals("3", formatNumber(3.0))
        assertEquals("2.5", formatNumber(2.5))
        assertEquals("1/8", formatChallengeRating(0.125))
        assertEquals("1/2", formatChallengeRating(0.5))
        assertEquals("12", formatChallengeRating(12.0))
        assertEquals("50" to Coin.Gold, coinsOf(5000.0))
        assertEquals("5" to Coin.Silver, coinsOf(50.0))
        assertEquals("3" to Coin.Copper, coinsOf(3.0))
        assertEquals("Very rare", capitalizeValue("very rare"))
    }

    @Test
    fun catalogUsesOnlyContractKeysAndHasQuickFacetsForTheMainKinds() {
        listOf(Kind.Spell, Kind.Monster, Kind.Item, Kind.Feat).forEach { kind ->
            val specs = FacetCatalog.forKind(kind)
            assertTrue("$kind has quick facets", specs.count { it.quick } in 2..5)
            assertEquals("$kind keys are unique", specs.size, specs.map { it.key }.toSet().size)
        }
        assertTrue(FacetCatalog.forKind(Kind.Condition).isEmpty())
    }

    @Test
    fun everyCatalogKeyHasATitle() {
        val keys =
            Kind.entries
                .flatMap { FacetCatalog.forKind(it) }
                .map { it.key }
                .toSet()

        assertEquals(emptySet<String>(), keys - FacetLabelRes.titles.keys)
    }

    @Test
    fun toggleAddsAndRemovesValues() {
        val filter = EntryFilter.None.toggle("school", "evocation").toggle("school", "illusion")

        assertEquals(setOf("evocation", "illusion"), filter.values["school"])
        assertTrue(filter.toggle("school", "evocation").toggle("school", "illusion").isEmpty)
    }
}
