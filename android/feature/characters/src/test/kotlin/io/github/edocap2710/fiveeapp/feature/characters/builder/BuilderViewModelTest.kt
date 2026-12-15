package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.lifecycle.SavedStateHandle
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.feature.characters.FakeCharacterRepository
import io.github.edocap2710.fiveeapp.feature.characters.FakeDetails
import io.github.edocap2710.fiveeapp.feature.characters.FakePreferences
import io.github.edocap2710.fiveeapp.feature.characters.FakeRulesSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BuilderViewModelTest {
    private val characters = FakeCharacterRepository()
    private val savedState = SavedStateHandle()
    private val fighter = EntryId("class:fighter|xphb")
    private val wizard = EntryId("class:wizard|xphb")
    private val cleric = EntryId("class:cleric|phb")
    private val human = EntryId("race:human|xphb")
    private val soldier = EntryId("background:soldier|xphb")

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(
        edition: Edition = Edition.Modern,
        characterId: Long? = null,
    ): BuilderViewModel {
        val source = FakeRulesSource()
        // Every die shows 4.
        return BuilderViewModel(
            characterId,
            levelUp = false,
            start = null,
            characters,
            FakePreferences(edition),
            CharacterRulesLoader(source),
            source,
            savedState,
            FakeDetails.sources,
        ) { 4 }
    }

    private fun forgetDraft() = savedState.keys().forEach { savedState.remove<Any>(it) }

    private val BuilderViewModel.state get() = uiState.value

    private fun BuilderViewModel.pick(
        topic: ChoiceTopic,
        vararg values: String,
    ) = values.forEach { value -> onToggleOption(state.rules.choices.first { it.topic == topic }, value) }

    @Test
    fun theEditionFollowsTheSettings() {
        assertEquals(RulesEdition.Edition2014, viewModel(Edition.Classic).state.edition)
        forgetDraft()
        assertEquals(RulesEdition.Edition2024, viewModel(Edition.Modern).state.edition)
    }

    @Test
    fun aCompleteFighterIsSavedWithItsLogNamesAndArmor() {
        val model = viewModel()
        model.onSelectClass(fighter)
        model.onSelectSpecies(human)
        model.onSelectSize(Size.Medium)
        model.onSelectBackground(soldier)
        model.onStep(BuilderStep.Abilities)
        model.onPlusTwo(Ability.Strength)
        model.onPlusOne(Ability.Constitution)
        model.pick(ChoiceTopic.Skills, "athletics", "perception")
        model.pick(ChoiceTopic.Languages, "language:orc|xphb", "language:elvish|xphb")
        model.pick(ChoiceTopic.EquipmentOption, "A")
        model.onNameChange("Aria")

        assertEquals(emptySet<BuilderStep>(), model.state.incompleteSteps)
        val sheet = checkNotNull(model.state.evaluation).sheet
        assertEquals(
            17,
            sheet.abilities
                .getValue(Ability.Strength)
                .score.value,
        )
        assertEquals(16, sheet.armorClass.value)
        model.onSave()
        model.onSave()

        val saved =
            characters.saved.value.values
                .single()
        assertEquals(saved.id, model.state.savedId)
        assertEquals("Aria", saved.name)
        assertEquals("Fighter", saved.names[fighter])
    }

    @Test
    fun goingBackAndForwardKeepsThePicks() {
        val model = viewModel()
        model.onSelectClass(fighter)
        model.onNext()
        model.onSelectSpecies(human)
        model.onPrevious()
        model.onNext()

        assertEquals(BuilderStep.Species, model.state.step)
        assertEquals(fighter.value, model.state.classId)
        assertEquals(human.value, model.state.speciesId)
    }

    @Test
    fun changingTheClassDropsThePicksItNoLongerOffers() {
        val model = viewModel()
        model.onSelectClass(fighter)
        model.pick(ChoiceTopic.Skills, "athletics")
        model.pick(ChoiceTopic.EquipmentOption, "A")

        model.onSelectClass(wizard)

        assertEquals(emptyMap<Any, Any>(), model.state.selections)
        assertTrue(
            model.state.log.decisions
                .none { it is Decision.Equip },
        )
        assertTrue(
            model.state.evaluation
                ?.problems
                .orEmpty()
                .isEmpty(),
        )
    }

    @Test
    fun theSpellsStepIsOnlyForCasters() {
        val model = viewModel()
        model.onSelectClass(fighter)
        assertFalse(BuilderStep.Spells in model.state.steps)

        model.onSelectClass(wizard)
        assertTrue(BuilderStep.Spells in model.state.steps)
    }

    @Test
    fun aSpellTakenOutOfTheSpellbookCanStillBeUnprepared() {
        val model = viewModel()
        model.onSelectClass(wizard)
        model.pick(ChoiceTopic.Spellbook, "spell:shield|xphb", "spell:sleep|xphb")
        model.pick(ChoiceTopic.ClassSpells, "spell:shield|xphb")
        model.pick(ChoiceTopic.Spellbook, "spell:shield|xphb")

        val prepared =
            model.state.rules.choices
                .first { it.topic == ChoiceTopic.ClassSpells }
        assertEquals(1, model.state.problemsOf(prepared.id).size)
        val offered = model.state.optionsOf(prepared).map { it.value }
        assertEquals(listOf("spell:sleep|xphb", "spell:shield|xphb"), offered)

        model.pick(ChoiceTopic.ClassSpells, "spell:shield|xphb")
        assertEquals(emptyList<Any>(), model.state.problemsOf(prepared.id))
    }

    @Test
    fun aLanguageTheCharacterHasIsNotOfferedAgainButItsOwnPickStays() {
        val model = viewModel()
        model.onSelectSpecies(human)
        model.pick(ChoiceTopic.Languages, "language:orc|xphb")

        val languages =
            model.state.rules.choices
                .first { it.topic == ChoiceTopic.Languages }
        assertEquals(setOf("language:common|xphb"), model.state.alreadyKnown(languages))
    }

    @Test
    fun theSubclassListComesBackAfterSwitchingClasses() {
        val model = viewModel(Edition.Classic)
        model.onSelectClass(cleric)
        assertEquals(1, model.state.subclasses.size)
        assertTrue(BuilderStep.Class in model.state.incompleteSteps)

        model.onSelectClass(fighter)
        assertEquals(0, model.state.subclasses.size)

        model.onSelectClass(cleric)
        assertEquals(1, model.state.subclasses.size)
    }

    @Test
    fun rolledScoresAreAssignedInOrderAndSwapped() {
        val model = viewModel()
        assertNull(
            model.state.log.decisions
                .firstOrNull { it is Decision.SetAbilityScores },
        )

        model.onScoreMethod(AbilityScoreMethod.Rolled)
        assertNull(
            model.state.log.decisions
                .firstOrNull { it is Decision.SetAbilityScores },
        )

        model.onRoll()
        model.onAssignRoll(Ability.Charisma, 0)

        assertEquals(5, model.state.abilities.rolled[Ability.Strength])
        assertEquals(0, model.state.abilities.rolled[Ability.Charisma])
        val sheet = checkNotNull(model.state.evaluation).sheet
        assertEquals(
            12,
            sheet.abilities
                .getValue(Ability.Charisma)
                .score.value,
        )
    }

    @Test
    fun theDraftSurvivesProcessDeath() {
        val first = viewModel()
        first.onSelectClass(wizard)
        first.onNameChange("Elminster")
        first.onStep(BuilderStep.Spells)

        val restored = viewModel()

        assertEquals(wizard.value, restored.state.classId)
        assertEquals("Elminster", restored.state.name)
        assertEquals(BuilderStep.Spells, restored.state.step)
    }

    @Test
    fun editingUpdatesTheCharacterAndKeepsItsEdition() {
        val model = viewModel(Edition.Classic)
        model.onSelectClass(cleric)
        model.onNameChange("Brother")
        model.onSave()
        val id = checkNotNull(model.state.savedId)
        forgetDraft()

        val edit = viewModel(Edition.Modern, characterId = id)
        assertTrue(edit.state.editing)
        assertEquals(RulesEdition.Edition2014, edit.state.edition)
        edit.onSelectSpecies(human)
        edit.onSave()

        val saved =
            characters.saved.value.values
                .single()
        val species = saved.log?.decisions?.filterIsInstance<Decision.ChooseSpecies>()
        assertEquals(human.value, species?.single()?.speciesId)
    }
}
