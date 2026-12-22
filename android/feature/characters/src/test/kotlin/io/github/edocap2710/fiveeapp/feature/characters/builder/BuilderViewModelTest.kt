package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.lifecycle.SavedStateHandle
import io.github.edocap2710.fiveeapp.core.data.character.CharacterProfile
import io.github.edocap2710.fiveeapp.core.data.character.Portrait
import io.github.edocap2710.fiveeapp.core.data.character.PortraitCrop
import io.github.edocap2710.fiveeapp.core.data.character.ProfileField
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.model.BookPreset
import io.github.edocap2710.fiveeapp.core.model.BookScope
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.CharacterBooks
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.Size
import io.github.edocap2710.fiveeapp.core.ui.books.BookChange
import io.github.edocap2710.fiveeapp.feature.characters.FakeCharacterRepository
import io.github.edocap2710.fiveeapp.feature.characters.FakeDetails
import io.github.edocap2710.fiveeapp.feature.characters.FakeLibrary
import io.github.edocap2710.fiveeapp.feature.characters.FakePreferences
import io.github.edocap2710.fiveeapp.feature.characters.FakeRulesSource
import io.github.edocap2710.fiveeapp.feature.characters.details.DetailsSources
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.runBlocking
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

@OptIn(ExperimentalCoroutinesApi::class)
class BuilderViewModelTest {
    private val characters = FakeCharacterRepository()
    private val savedState = SavedStateHandle()
    private val library = FakeLibrary(FakeLibrary.books)
    private val characterDrafts = FakeDetails.CharactersDrafts()
    private val drafts = characterDrafts.details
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
        draft: String? = null,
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
            library,
            source,
            savedState,
            DetailsSources(FakeDetails.suggestions, FakeDetails.cropper, drafts),
            DraftSaving(characterDrafts, drafts, CoroutineScope(Dispatchers.Unconfined)),
            draft,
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
    fun aNewCharacterStartsFromTheEditionAndASavedOneDoesNot() {
        assertEquals(BuilderStep.Edition, viewModel().state.step)
        assertEquals(BuilderStep.Edition, viewModel().state.steps.first())

        val id = runBlocking { characters.create("Aria", CharacterLog(RulesEdition.Edition2024), emptyMap()) }
        forgetDraft()
        val editing = viewModel(characterId = id)
        assertEquals(BuilderStep.Class, editing.state.step)
        assertFalse(BuilderStep.Edition in editing.state.steps)
    }

    @Test
    fun theFilterHoldsOnlyTheBooksAndPresetsOfTheEdition() {
        val shelf = checkNotNull(viewModel().state.shelf)

        assertEquals(
            setOf("XPHB", "EFA"),
            shelf.sections
                .flatMap { it.books }
                .map { it.book.id }
                .toSet(),
        )
        assertEquals(
            setOf(Edition.Modern),
            shelf.presets.keys
                .map { it.edition }
                .toSet(),
        )
        assertEquals(BookPreset(Edition.Modern, BookScope.Full), shelf.preset)
    }

    @Test
    fun anotherEditionStartsOverButKeepsTheScoresAndTheName() {
        val model = viewModel()
        model.onNameChange("Aria")
        model.onSelectClass(fighter)
        model.onStep(BuilderStep.Abilities)
        val scores =
            model.state.log.decisions
                .filterIsInstance<Decision.SetAbilityScores>()

        model.onEdition(RulesEdition.Edition2014)

        assertEquals(RulesEdition.Edition2014, model.state.edition)
        assertEquals(scores, model.state.log.decisions)
        assertEquals("Aria", model.state.name)
        assertEquals(BookPreset(Edition.Classic, BookScope.Full), model.state.shelf?.preset)
        model.onSelectClass(cleric)
        assertEquals(cleric.value, model.state.classId)
    }

    @Test
    fun theBooksAreSavedWithTheCharacterAndKeepWhatItHas() {
        val model = viewModel()
        model.onSelectClass(fighter)
        model.onBooks(BookChange.Toggle("XPHB", false))
        model.onBooks(BookChange.Toggle("EFA", false))
        assertEquals(CharacterBooks(), model.state.log.books)
        assertEquals("the class picked before stays", fighter.value, model.state.classId)

        model.onBooks(BookChange.Preset(BookPreset(Edition.Modern, BookScope.Core)))
        model.onNameChange("Aria")
        model.onSave()

        val saved =
            characters.saved.value.values
                .single()
        assertEquals(CharacterBooks("2024:core", setOf("XPHB")), saved.log?.books)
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
        model.onNext()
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

    // Leaving the builder

    @Test
    fun aNewCharacterLeftInTheBuilderIsOpenedAgainFromItsDraft() {
        val left = viewModel()
        left.onSelectClass(wizard)
        left.onNameChange("Elminster")
        left.details.onText(ProfileField.Flaws, "Hums")
        left.onStep(BuilderStep.Spells)
        forgetDraft()

        val key =
            characterDrafts.kept.value.keys
                .single()
        val opened = viewModel(draft = key)

        assertEquals(wizard.value, opened.state.classId)
        assertEquals("Elminster", opened.state.name)
        assertEquals("Hums", opened.details.details.profile.flaws)
        assertEquals(BuilderStep.Spells, opened.state.step)
        opened.onSave()
        assertTrue("the draft has served", characterDrafts.kept.value.isEmpty())
        assertTrue(drafts.kept.isEmpty())
    }

    @Test
    fun aCharacterWithNothingPickedLeavesNoDraft() {
        val model = viewModel()
        model.onStep(BuilderStep.Abilities)
        model.onStep(BuilderStep.Class)
        assertTrue(characterDrafts.kept.value.isEmpty())

        model.onSelectClass(fighter)
        val draft =
            characterDrafts.kept.value.values
                .single()
        assertEquals("Fighter", draft.document.entryNames()[fighter])
    }

    @Test
    fun aDraftLeftInALevelOpensOnItsLevels() {
        val model = viewModel()
        model.onSelectClass(fighter)
        model.onGainLevel()
        assertEquals(2, model.state.level)
        forgetDraft()

        val opened =
            viewModel(
                draft =
                    characterDrafts.kept.value.keys
                        .single(),
            )
        assertNull(opened.state.level)
        assertEquals(BuilderStep.Levels, opened.state.step)
    }

    @Test
    fun onlyTheChangesToASavedCharacterWouldBeLost() {
        val new = viewModel()
        new.onSelectClass(fighter)
        assertFalse("it is kept as a draft", new.state.changed)
        new.onNameChange("Aria")
        new.onSave()
        val id = checkNotNull(new.state.savedId)
        forgetDraft()

        val edit = viewModel(characterId = id)
        edit.onStep(BuilderStep.Species)
        assertFalse(edit.state.changed)
        edit.onNameChange("Ari")
        assertTrue(edit.state.changed)
        edit.onNameChange("Aria")
        assertFalse(edit.state.changed)
        edit.onSelectSpecies(human)
        assertTrue(edit.state.changed)
        assertTrue("after the process ends too", viewModel(characterId = id).state.changed)
        assertTrue(characterDrafts.kept.value.isEmpty())
    }

    @Test
    fun backGoesOneStepAndFromALevelToTheCharacter() {
        val model = viewModel()
        assertFalse(model.state.canGoBack)
        model.onSelectClass(fighter)
        model.onStep(BuilderStep.Species)
        model.onBack()
        assertEquals(BuilderStep.Class, model.state.step)

        model.onGainLevel()
        assertEquals(BuilderStep.LevelClass, model.state.step)
        assertTrue(model.state.canGoBack)
        model.onBack()
        assertNull(model.state.level)
        assertEquals(BuilderStep.Levels, model.state.step)
    }

    @Test
    fun whatIsStillToPickIsTold() {
        val model = viewModel()
        assertEquals(listOf(BuilderStep.Class, BuilderStep.Species, BuilderStep.Background), model.state.missingPicks)

        model.onSelectClass(fighter)
        model.onSelectBackground(soldier)
        assertEquals(listOf(BuilderStep.Species), model.state.missingPicks)
    }

    // Roleplay details

    @Test
    fun theDetailsWaitInADraftUntilTheCharacterIsSaved() {
        val model = viewModel()
        model.onSelectBackground(soldier)
        model.details.onText(ProfileField.Flaws, "Hums")
        model.details.onPicturePicked("face")
        model.details.onCrop(PortraitCrop())
        model.onNameChange("Aria")

        // The process ends: a new one finds the draft by the key in the saved state.
        val restored = viewModel()
        assertEquals("Hums", restored.details.details.profile.flaws)
        restored.onSave()

        val saved =
            characters.saved.value.values
                .single()
        assertEquals("Hums", saved.profile.flaws)
        assertEquals(Portrait("face at 1.0".toByteArray()), characters.portraits[saved.id])
        assertTrue("the draft has served", drafts.kept.isEmpty())
    }

    @Test
    fun theDetailsAreNeverSomethingLeftToDecide() {
        val model = viewModel()

        assertTrue(BuilderStep.Roleplay in model.state.steps)
        assertFalse(BuilderStep.Roleplay in model.state.incompleteSteps)
        assertEquals(BuilderStep.Details, model.state.steps.last())
    }

    @Test
    fun editingACharacterChangesItsDetailsOnlyWhenSaved() =
        runTest {
            val log = CharacterLog(RulesEdition.Edition2024, listOf(Decision.GainClassLevel(fighter.value)))
            val id = characters.create("Aria", log, emptyMap(), CharacterProfile(age = "30"), Portrait(byteArrayOf(1)))
            val model = viewModel(characterId = id)
            assertEquals("30", model.details.details.profile.age)

            model.details.onText(ProfileField.Age, "31")
            model.details.onRemovePortrait()
            assertEquals(
                "30",
                characters.saved.value
                    .getValue(id)
                    .profile.age,
            )
            model.onSave()

            assertEquals(
                "31",
                characters.saved.value
                    .getValue(id)
                    .profile.age,
            )
            assertNull(characters.portraits[id])
        }

    @Test
    fun theSuggestionsFollowTheBackground() {
        val model = viewModel()
        model.onSelectBackground(FakeDetails.acolyte)
        assertEquals(
            3,
            model.details.uiState.value.suggestions[ProfileField.Ideals]
                .size,
        )

        model.onSelectBackground(soldier)
        assertTrue(
            model.details.uiState.value.suggestions[ProfileField.Ideals]
                .isEmpty(),
        )
    }
}
