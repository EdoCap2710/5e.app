package io.github.edocap2710.fiveeapp.core.model.facets

import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.fixture
import kotlinx.serialization.SerializationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class FacetsRoundTripTest {
    private fun decode(json: String): Facets = FiveeJson.decodeFromString(Facets.serializer(), json)

    @Test
    fun spellFacetsAreReadWithTheirTypes() {
        val facets = decode(fixture("facets-spell.json"))

        assertEquals(3.0, facets.number("level"))
        assertEquals("evocation", facets.text("school"))
        assertEquals(false, facets.flag("ritual"))
        assertEquals(listOf("sorcerer", "wizard"), facets.texts("classes"))
        assertEquals(150.0, facets.number("rangeFeet"))
    }

    @Test
    fun monsterFacetsKeepFractionsAndCasing() {
        val facets = decode(fixture("facets-monster.json"))

        assertEquals("1/8", facets.text("cr"))
        assertEquals(0.125, facets.number("crValue"))
        assertEquals(listOf("C", "DR"), facets.texts("languages"))
        assertEquals(true, facets.flag("spellcaster"))
    }

    @Test
    fun facetsSurviveEncodeThenDecode() {
        listOf("facets-spell.json", "facets-monster.json").forEach { name ->
            val facets = decode(fixture(name))

            val again = decode(FiveeJson.encodeToString(Facets.serializer(), facets))

            assertEquals(name, facets, again)
        }
    }

    @Test
    fun missingKeysGiveNullOrEmpty() {
        val facets = decode("{}")

        assertEquals(Facets.Empty, facets)
        assertNull(facets.text("school"))
        assertNull(facets.number("level"))
        assertNull(facets.flag("ritual"))
        assertTrue(facets.texts("classes").isEmpty())
    }

    @Test
    fun singleStringCountsAsOneElementArray() {
        assertEquals(listOf("evocation"), decode("""{"school":"evocation"}""").texts("school"))
    }

    @Test
    fun nestedObjectsAreRejected() {
        try {
            decode("""{"bad":{"x":1}}""")
            fail("expected a SerializationException")
        } catch (expected: SerializationException) {
            assertTrue(expected.message.orEmpty().contains("bad"))
        }
    }
}
