package io.github.edocap2710.fiveeapp.core.data.character

import io.github.edocap2710.fiveeapp.core.data.rules.RulesEntry
import io.github.edocap2710.fiveeapp.core.data.rules.RulesSource
import io.github.edocap2710.fiveeapp.core.model.ContentVisibility
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntrySummary
import io.github.edocap2710.fiveeapp.core.model.FiveeJson
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.facets.EntryFilter
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Reads the suggestions of real backgrounds: `character/backgrounds.json` holds their rules data as the pipeline
 * built it at v2.42.0, with the suggestions cut to their first words.
 */
class CharacteristicSuggestionsTest {
    private object Backgrounds : RulesSource {
        private val rules =
            checkNotNull(javaClass.getResourceAsStream("/character/backgrounds.json"))
                .bufferedReader()
                .use { FiveeJson.parseToJsonElement(it.readText()).jsonObject }

        override suspend fun entries(ids: Collection<EntryId>): Map<EntryId, RulesEntry> =
            ids
                .filter { it.value in rules }
                .associateWith {
                    RulesEntry(it, Kind.Background, it.value, "", Edition.Classic, null, rules[it.value]?.jsonObject)
                }

        override suspend fun members(
            kind: Kind,
            filter: EntryFilter,
            visibility: ContentVisibility,
        ): List<EntrySummary> = error("suggestions come from one background")

        override suspend fun parents(
            kind: Kind,
            visibility: ContentVisibility,
        ): Set<EntryId> = error("suggestions come from one background")

        override suspend fun sectionTitles(id: EntryId): List<String> = error("suggestions come from the rules data")
    }

    private val source = RulesCharacteristicSource(Backgrounds)

    private suspend fun suggestionsOf(id: String) = source.suggestions(EntryId(id))

    private fun CharacteristicSuggestions.counts() = listOf(personalityTraits, ideals, bonds, flaws).map { it.size }

    @Test
    fun theTablesOfTheBackgroundGiveTheFourFields() =
        runTest {
            val acolyte = suggestionsOf("background:acolyte|phb")

            assertEquals(listOf(8, 6, 6, 6), acolyte.counts())
            assertEquals("I idolize a particular hero of", acolyte[ProfileField.PersonalityTraits].first().text)
            assertEquals(
                CharacteristicSuggestion("Tradition. The ancient traditions of worship", "Lawful"),
                acolyte[ProfileField.Ideals].first(),
            )
            assertEquals("I would die to recover an", acolyte[ProfileField.Bonds].first().text)
            assertEquals("I judge others harshly, and myself", acolyte[ProfileField.Flaws].first().text)
            assertTrue(acolyte[ProfileField.Backstory].isEmpty())
        }

    @Test
    fun tablesOfAnySizeAreRead() =
        runTest {
            assertEquals(listOf(12, 12, 12, 12), suggestionsOf("background:haunted one|vrgr").counts())
            assertEquals(listOf(6, 6, 4, 4), suggestionsOf("background:volstrucker agent|egw").counts())
        }

    @Test
    fun aBackgroundMayUseTheTablesOfAnother() =
        runTest {
            val soldier = suggestionsOf("background:soldier|phb")

            assertEquals(listOf(8, 6, 6, 6), soldier.counts())
            assertEquals(soldier, suggestionsOf("background:city watch|scag"))
        }

    @Test
    fun aBackgroundMayHaveATableForSomeFieldsOnly() =
        runTest { assertEquals(listOf(6, 0, 0, 0), suggestionsOf("background:lorehold student|scc").counts()) }

    @Test
    fun aBackgroundWithoutTablesSuggestsNothing() =
        runTest {
            assertEquals(CharacteristicSuggestions(), suggestionsOf("background:acolyte|xphb"))
            assertEquals(CharacteristicSuggestions(), suggestionsOf("background:gone|xyz"))
        }
}
