package io.github.edocap2710.fiveeapp.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class EntryGroupsTest {
    private val sources =
        listOf(
            book("PHB", SourceType.Core, Edition.Classic, "2014-08-19"),
            book("XPHB", SourceType.Core, Edition.Modern, "2024-09-17"),
            book("XGE", SourceType.Supplement, Edition.Classic, "2017-11-21"),
            book("WoW", SourceType.Setting, Edition.Modern, "2025-11-11"),
            book("LMoP", SourceType.Adventure, Edition.Classic, "2014-07-15"),
        ).associateBy { it.id }

    @Test
    fun coreBooksComeBeforeSupplementsSettingsAndAdventures() {
        val ranked =
            EntryGroups.rank(
                listOf(
                    version("LMoP", Edition.Classic),
                    version("WoW", Edition.Modern),
                    version("XGE", Edition.Classic),
                ),
                Edition.Modern,
                sources,
            )

        assertEquals(listOf("XGE", "WoW", "LMoP"), ranked.map { it.source })
    }

    @Test
    fun withinATierTheChosenEditionComesFirst() {
        val versions = listOf(version("PHB", Edition.Classic), version("XPHB", Edition.Modern))

        assertEquals(listOf("XPHB", "PHB"), EntryGroups.rank(versions, Edition.Modern, sources).map { it.source })
        assertEquals(listOf("PHB", "XPHB"), EntryGroups.rank(versions, Edition.Classic, sources).map { it.source })
    }

    @Test
    fun thenTheEarliestBookAndUnknownBooksLast() {
        val ranked =
            EntryGroups.rank(
                listOf(
                    version("ZZZ", Edition.Classic),
                    version("XGE", Edition.Classic),
                    version("ABC", Edition.Classic),
                ),
                Edition.Classic,
                sources + ("ABC" to book("ABC", SourceType.Supplement, Edition.Classic, "2016-01-01")),
            )

        assertEquals(listOf("ABC", "XGE", "ZZZ"), ranked.map { it.source })
    }

    @Test
    fun onlySubclassesAndFeaturesNeedTheSameSubtitle() {
        assertEquals(setOf(Kind.Subclass, Kind.ClassFeature, Kind.SubclassFeature), EntryGroups.subtitleKeyedKinds)
    }

    private fun version(
        source: String,
        edition: Edition,
    ) = EntryVersion(EntryId("spell:x|${source.lowercase()}"), source, edition)

    private fun book(
        id: String,
        type: SourceType,
        edition: Edition,
        published: String,
    ) = SourceBook(id, id, id, edition, published, type, entryCount = 1)
}
