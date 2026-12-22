package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.lifecycle.SavedStateHandle
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceOption
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.feature.characters.FakeCharacterRepository
import io.github.edocap2710.fiveeapp.feature.characters.FakeDetails
import io.github.edocap2710.fiveeapp.feature.characters.FakeLibrary
import io.github.edocap2710.fiveeapp.feature.characters.FakePreferences
import io.github.edocap2710.fiveeapp.feature.characters.FakeRulesSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** What the player may take, swap or copy without ever being asked to: Tasha's options, the origin, the spellbook. */
@OptIn(ExperimentalCoroutinesApi::class)
class OptionalChoicesTest {
    private val characters = FakeCharacterRepository()
    private val monk = "class:monk|phb"
    private val wizard = "class:wizard|xphb"
    private val elf = "race:elf (high)|phb"

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun builder(
        edition: Edition,
        id: Long? = null,
        start: BuilderStart? = null,
    ) = BuilderViewModel(
        id,
        levelUp = false,
        start,
        characters,
        FakePreferences(edition),
        CharacterRulesLoader(FakeRulesSource()),
        FakeLibrary(),
        FakeRulesSource(),
        SavedStateHandle(),
        FakeDetails.sources,
        FakeDetails.drafting,
    )

    private val BuilderViewModel.state get() = uiState.value

    private fun spec(
        id: String,
        topic: ChoiceTopic,
        optional: Boolean = false,
    ) = ChoiceSpec(ChoiceId(id), topic, 1, emptyList<ChoiceOption>(), EntryId("feat:x|phb"), "X", optional = optional)

    @Test
    fun tashasFeaturesAreLastAndNeverMissing() =
        runTest {
            val model = builder(Edition.Classic)
            model.onSelectClass(EntryId(monk))
            assertFalse(
                model.state.rules.choices
                    .any { it.topic == ChoiceTopic.OptionalClassFeatures },
            )
            model.onGainLevel()
            val optional = model.state.choicesOf(BuilderStep.Choices).last()
            assertEquals("$monk#optional:2", optional.id.value)
            assertFalse(BuilderStep.Choices in model.state.incompleteSteps)
            assertFalse(model.state.explainedIn(BuilderStep.Choices).isEmpty())

            val dedicated = "classfeature:dedicated weapon|monk|phb|2|tce"
            model.onToggleOption(optional, dedicated)
            assertTrue(EntryId(dedicated) in model.state.classFeatures)
            model.onToggleOption(model.state.choicesOf(BuilderStep.Choices).last { it.id == optional.id }, dedicated)
            assertFalse(EntryId(dedicated) in model.state.classFeatures)
        }

    @Test
    fun theOriginIsCustomizedInTheSpeciesStep() =
        runTest {
            val model = builder(Edition.Classic)
            model.onSelectSpecies(EntryId(elf))
            val custom = checkNotNull(model.state.customOrigin)
            assertEquals(emptyList<ChoiceSpec>(), model.state.originSwaps)
            assertFalse(BuilderStep.Species in model.state.incompleteSteps)

            model.onToggleOption(custom, ChoiceTopic.CUSTOM_ORIGIN)
            assertEquals(3, model.state.originSwaps.size)
            val dexterity = model.state.originSwaps.first()
            assertEquals("dex", dexterity.insteadOf?.value)
            model.onShowAllOptions(dexterity.id.value)
            model.onToggleOption(dexterity, "cha")
            assertFalse(
                "folds on its pick",
                model.state.lists
                    .getValue(dexterity.id.value)
                    .showAll,
            )
            assertEquals(mapOf(Ability.Intelligence to 1, Ability.Charisma to 2), model.state.speciesIncreases)
            assertFalse(BuilderStep.Species in model.state.incompleteSteps)

            model.onSelectSpecies(EntryId("race:orc|xphb"))
            assertNull(model.state.customOrigin)
        }

    @Test
    fun aSpellIsCopiedIntoTheBookFromTheSheet() =
        runTest {
            val id =
                characters.create(
                    "Elminster",
                    CharacterLog(
                        RulesEdition.Edition2024,
                        listOf(
                            Decision.SetAbilityScores(
                                AbilityScoreMethod.Manual,
                                AbilityScores.of(8, 12, 14, 15, 13, 10),
                            ),
                            Decision.GainClassLevel(wizard),
                            Decision.GainClassLevel(wizard),
                        ),
                    ),
                    emptyMap(),
                )
            val copied = "$wizard#spellbook:copied"
            val model = builder(Edition.Modern, id, BuilderStart(2, BuilderStep.Spells, copied))

            assertEquals(2 to BuilderStep.Spells, model.state.level to model.state.step)
            assertEquals(copied, model.state.focus)
            assertTrue(
                "its list is open",
                model.state.lists
                    .getValue(copied)
                    .showAll,
            )
            val spec = model.state.choicesOf(BuilderStep.Spells).last()
            assertTrue(spec.isCopiedSpells)
            val asked = model.state.pending
            model.onToggleOption(spec, "spell:sleep|xphb")
            model.onToggleOption(spec, "spell:alarm|xphb")
            assertEquals("the free spells of the levels are still to pick", asked, model.state.pending)
            model.onSave()

            val saved = characters.saved.value.getValue(id)
            assertEquals(listOf("spell:sleep|xphb", "spell:alarm|xphb"), saved.log?.selections?.get(ChoiceId(copied)))
        }

    @Test
    fun choicesOfAFeatTakenAgainAreWhereThoseOfTheFirstTimeAre() {
        assertEquals(BuilderStep.Spells, spec("feat:x|phb#2:spells:alt", ChoiceTopic.Alternative).step)
        assertEquals(BuilderStep.Spells, spec("feat:x|phb#spells:alt", ChoiceTopic.Alternative).step)
        assertEquals(BuilderStep.Choices, spec("feat:x|phb#2:tools:alt", ChoiceTopic.Alternative).step)
        assertEquals(BuilderStep.Species, spec("race:x|phb#origin:skill:stealth", ChoiceTopic.Skills, true).step)
    }

    @Test
    fun aClassSaysItsHitDieAndMainAbilities() =
        runTest {
            val facts = builder(Edition.Classic).state.classFacts
            assertEquals(ClassFacts(8, listOf(Ability.Dexterity, Ability.Wisdom)), facts[EntryId(monk)])
        }
}
