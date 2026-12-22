package io.github.edocap2710.fiveeapp.core.data.officialsheet

import io.github.edocap2710.fiveeapp.core.data.character.CharacterDocument
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterPlayer
import io.github.edocap2710.fiveeapp.core.data.rules.picks
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetLoader
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetFixture
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.sheet.SheetLayout
import io.github.edocap2710.fiveeapp.core.sheet.SheetTemplates
import io.github.edocap2710.fiveeapp.core.sheet.SheetText
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** What the builder's choices leave on the in-app sheet and on the official ones, and in the saved document. */
class ChoicesOnSheetsTest {
    private suspend fun CharacterPlayer.model(): CharacterSheetModel {
        // Through the saved document, as the app reads it.
        log = checkNotNull(CharacterDocument.decode(CharacterDocument.of(log, emptyMap()).encode())).toLog()
        val rules = rules()
        return CharacterSheetLoader(SheetFixture()).load("Test", log, rules, rules.evaluate(log).sheet)
    }

    private fun CharacterSheetModel.on(
        layout: SheetLayout,
        text: SheetText,
    ): List<String> =
        OfficialSheetMapper(SheetTemplates.of(layout))
            .map(this)
            .values
            .text(text)
            .orEmpty()
            .split('\n')

    private fun CharacterSheetModel.detail(feature: String): String? =
        features.flatMap { it.features }.single { it.name == feature }.detail

    @Test
    fun tashasFeaturesStandWhereTheReplacedOnesWere() =
        runTest {
            val ranger = "class:ranger|phb"
            val player = CharacterPlayer(RulesEdition.Edition2014)
            repeat(6) { player.gain(ranger) }
            player.choose("$ranger#optional:1", "classfeature:favored foe|ranger|phb|1|tce")

            val sheet = player.model().on(SheetLayout.Sheet2014, SheetText.FeaturesAndTraits)

            assertTrue("Favored Foe" in sheet)
            assertFalse("Favored Enemy" in sheet)
            assertTrue(sheet.toString(), "Natural Explorer improvement" in sheet)
        }

    @Test
    fun plansFormsAndWeaponsAreBesideTheirFeature() =
        runTest {
            val artificer = "class:artificer|efa"
            val plans = "classfeature:replicate magic item|artificer|efa|2|efa"
            val maker = CharacterPlayer(RulesEdition.Edition2024)
            repeat(3) { maker.gain(artificer) }
            maker
                .choose("$plans#plans:2", "item:bag of holding|xdmg", "item:goggles of night|xdmg")
                .choose("$plans#swap:plans:3:out", "item:goggles of night|xdmg")
                .choose("$plans#swap:plans:3:in", "item:sending stones|xdmg")
            val expected = "Replicate Magic Item: Bag of Holding, Sending Stones"
            val sheet = maker.model()
            assertTrue(expected in sheet.on(SheetLayout.Sheet2024, SheetText.ClassFeatures))
            assertTrue(expected in sheet.on(SheetLayout.Sheet2024Book, SheetText.ClassFeatures))

            val monk = "class:monk|phb"
            val kensei = "subclass:kensei|monk|phb|xge"
            val feature = "subclassfeature:way of the kensei|monk|phb|kensei|xge|3|xge"
            val fighter = CharacterPlayer(RulesEdition.Edition2014)
            repeat(3) { fighter.gain(monk) }
            fighter
                .decide(Decision.ChooseSubclass(monk, kensei))
                .choose("$feature#melee", "item:longsword|phb")
                .choose("$feature#ranged", "item:longbow|phb")
            assertEquals("Longsword, Longbow", fighter.model().detail("Way of the Kensei"))
        }

    @Test
    fun aFeatTakenTwiceIsOneLineWithBothPicks() =
        runTest {
            val wizard = "class:wizard|phb"
            val adept = FeatureId("feat:elemental adept|phb")
            val player = CharacterPlayer(RulesEdition.Edition2014)
            repeat(8) { player.gain(wizard) }
            listOf(4 to "fire", 8 to "cold").forEach { (level, type) ->
                val picks = mapOf(ChoiceId("$wizard#feat:$level:damage") to listOf(type))
                player.decide(Decision.ImproveAbilities(wizard, level, Improvement.Feat(adept, picks)))
            }
            val sheet = player.model()
            assertEquals("Fire, Cold", sheet.detail("Elemental Adept"))
            assertTrue("Elemental Adept: Fire, Cold" in sheet.on(SheetLayout.Sheet2014, SheetText.FeaturesAndTraits))
        }

    @Test
    fun aSpellCopiedIntoTheBookIsInItAndCountsAgainstNothing() =
        runTest {
            val wizard = "class:wizard|xphb"
            val player = CharacterPlayer(RulesEdition.Edition2024).gain(wizard).complete()
            val free = {
                player.log.picks
                    .getValue(ChoiceId("$wizard#spellbook:1"))
                    .toSet()
            }
            val spell =
                player
                    .rules()
                    .choices
                    .single { it.id.value == "$wizard#spellbook:copied" }
                    .options
                    .last { it.value !in free() }
                    .value
            player.choose("$wizard#spellbook:copied", spell)

            assertEquals(emptyList<Any>(), player.evaluation().pending)
            assertEquals(6, free().size)
            val copied =
                player
                    .model()
                    .spells
                    .flatMap { it.spells }
                    .single { it.entry.id.value == spell }
            assertFalse("in the book, not prepared", copied.ready)
            val prepared = player.rules().choices.single { it.id.value == "$wizard#spells:1" }
            assertTrue("it can be prepared", prepared.options.any { it.value == spell })
        }
}
