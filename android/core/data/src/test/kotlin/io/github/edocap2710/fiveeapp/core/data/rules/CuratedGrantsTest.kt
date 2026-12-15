package io.github.edocap2710.fiveeapp.core.data.rules

import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.ArmorTraining
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The curated grants against real feature ids (`rules/curated-grants.json`: every class and subclass feature
 * of v2.42.0 whose name and class they know).
 */
class CuratedGrantsTest {
    private val ids = FiveeJson.decodeFromString<List<String>>(rulesFixture("curated-grants.json"))

    private fun grant(id: String) = CuratedGrants.of(EntryId(id))

    @Test
    fun featuresOfTheSameNameDifferByBook() {
        // The 2024 Life and War domains train in nothing: Divine Order does.
        val without = ids.filter { grant(it) == null }
        assertEquals(
            listOf("life domain", "war domain"),
            without
                .filter {
                    it.endsWith(
                        "|xphb",
                    ) && " domain|" in it
                }.map { it.substringAfter(':').substringBefore('|') },
        )
        assertNotNull(grant("subclassfeature:life domain|cleric|xphb|life|phb|3|phb"))
        assertEquals(setOf(Ability.Wisdom), grant("classfeature:slippery mind|rogue|phb|15|phb")?.saves)
        assertEquals(
            setOf(Ability.Wisdom, Ability.Charisma),
            grant("classfeature:slippery mind|rogue|xphb|15|xphb")?.saves,
        )
        assertEquals(2, grant("subclassfeature:hunter|ranger|xphb|hunter|xphb|3|xphb")?.options?.size)
        assertEquals(3, grant("subclassfeature:hunter|ranger|phb|hunter|phb|3|phb")?.options?.size)
    }

    @Test
    fun theSameNameInAnotherClassGivesNothing() {
        assertNull(grant("classfeature:expertise|wizard|xphb|2|xphb"))
        assertEquals(
            setOf(ArmorTraining.Heavy),
            grant("subclassfeature:armorer|artificer|efa|armorer|efa|3|efa")?.armor,
        )
    }

    @Test
    fun toolsAndLanguagesComeFromTheCoreBookOfTheClass() {
        assertEquals("phb", CuratedGrants.coreBookOf("subclassfeature:armorer|artificer|tce|armorer|tce|3|tce"))
        assertEquals("xphb", CuratedGrants.coreBookOf("subclassfeature:armorer|artificer|efa|armorer|efa|3|efa"))
        assertEquals("xphb", CuratedGrants.coreBookOf("subclassfeature:scout|rogue|xphb|scout|xge|3|xge"))
    }
}
