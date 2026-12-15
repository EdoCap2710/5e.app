package io.github.edocap2710.fiveeapp.core.data.character

import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.body.Body
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reads the suggestions from real backgrounds: `character/backgrounds.json` holds their bodies as the pipeline built
 * them at v2.42.0, with long texts cut to their first words.
 */
class CharacteristicSuggestionsTest {
    private val bodies: Map<String, Body> =
        FiveeJson.decodeFromString(
            MapSerializer(String.serializer(), Body.serializer()),
            checkNotNull(javaClass.getResourceAsStream("/character/backgrounds.json")).bufferedReader().readText(),
        )

    private fun suggestionsOf(id: String) = characteristicsIn(bodies.getValue(id).blocks)

    private fun CharacteristicSuggestions.counts() = listOf(personalityTraits, ideals, bonds, flaws).map { it.size }

    @Test
    fun theTablesOfTheBackgroundGiveTheFourFields() {
        val acolyte = suggestionsOf("background:acolyte|phb")

        assertEquals(listOf(8, 6, 6, 6), acolyte.counts())
        assertEquals("I idolize a particular hero of", acolyte[ProfileField.PersonalityTraits].first())
        assertEquals("Tradition. The ancient traditions of worship", acolyte[ProfileField.Ideals].first())
        assertEquals("I would die to recover an", acolyte[ProfileField.Bonds].first())
        assertEquals("I judge others harshly, and myself", acolyte[ProfileField.Flaws].first())
        assertTrue(acolyte[ProfileField.Backstory].isEmpty())
    }

    /** Guilds call the first table "Trait", set the ideals' names in bold and have other tables with a die. */
    @Test
    fun otherHeadingsAndFormattingAreRead() {
        val azorius = suggestionsOf("background:azorius functionary|ggr")

        assertEquals(listOf(8, 6, 6, 6), azorius.counts())
        assertEquals("Guild. My guild is all that", azorius.ideals.first())
    }

    @Test
    fun tablesOfAnySizeAreRead() {
        assertEquals(listOf(12, 12, 12, 12), suggestionsOf("background:haunted one|vrgr").counts())
        assertEquals(listOf(6, 6, 4, 4), suggestionsOf("background:volstrucker agent|egw").counts())
    }

    @Test
    fun aBackgroundMayHaveATableForSomeFieldsOnly() {
        assertEquals(listOf(6, 0, 0, 0), suggestionsOf("background:lorehold student|scc").counts())
    }

    @Test
    fun aBackgroundWithoutTablesSuggestsNothing() {
        assertEquals(CharacteristicSuggestions(), suggestionsOf("background:acolyte|xphb"))
    }
}
