package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.lifecycle.SavedStateHandle
import io.github.edocap2710.fiveeapp.core.data.character.CharacterProfile
import io.github.edocap2710.fiveeapp.core.data.character.Portrait
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ClassLevel
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.FeatureId
import io.github.edocap2710.fiveeapp.core.rules.HitPointGain
import io.github.edocap2710.fiveeapp.core.rules.Improvement
import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.feature.characters.FakeCharacterRepository
import io.github.edocap2710.fiveeapp.feature.characters.FakeDetails
import io.github.edocap2710.fiveeapp.feature.characters.FakeLibrary
import io.github.edocap2710.fiveeapp.feature.characters.FakePreferences
import io.github.edocap2710.fiveeapp.feature.characters.FakeRulesSource
import io.github.edocap2710.fiveeapp.feature.characters.LevelActionsViewModel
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

/** Gaining, changing and taking back levels. */
@OptIn(ExperimentalCoroutinesApi::class)
class LevelUpViewModelTest {
    private val characters = FakeCharacterRepository()
    private val preferences = FakePreferences(Edition.Modern)
    private val loader = CharacterRulesLoader(FakeRulesSource())
    private val wizard = "class:wizard|xphb"
    private val fighter = "class:fighter|xphb"

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun builder(
        characterId: Long? = null,
        levelUp: Boolean = false,
        start: BuilderStart? = null,
        savedState: SavedStateHandle = SavedStateHandle(),
    ): BuilderViewModel {
        // Every die shows 4.
        return BuilderViewModel(
            characterId,
            levelUp,
            start,
            characters,
            preferences,
            loader,
            FakeLibrary(),
            FakeRulesSource(),
            savedState,
            FakeDetails.sources,
            FakeDetails.drafting,
        ) { 4 }
    }

    private val BuilderViewModel.state get() = uiState.value

    private fun BuilderViewModel.pick(
        topic: ChoiceTopic,
        vararg values: String,
    ) = values.forEach { value ->
        val offered = state.rules.choices.filter { it.topic == topic && it.level == (state.level ?: 1) }
        // Spells copied into the book come after those of the level.
        val spec = offered.lastOrNull { !it.optional } ?: offered.last()
        onToggleOption(spec, value)
    }

    /** A saved level 1 wizard with Int 15 and Con 14, whose Strength and Dexterity keep it from fighter. */
    private suspend fun savedWizard(): Long =
        characters.create(
            "Elminster",
            CharacterLog(
                RulesEdition.Edition2024,
                listOf(
                    Decision.SetAbilityScores(AbilityScoreMethod.Manual, AbilityScores.of(8, 12, 14, 15, 13, 10)),
                    Decision.ChooseSpecies("race:orc|xphb"),
                    Decision.GainClassLevel(wizard),
                    Decision.Equip(weaponIds = listOf("item:chosen on the sheet|xphb")),
                ),
            ),
            mapOf(EntryId(wizard) to "Wizard"),
        )

    private fun saved() =
        characters.saved.value.values
            .single()

    @Test
    fun aSavedCharacterGainsALevelWithOnlyWhatItBrings() =
        runTest {
            val model = builder(savedWizard(), levelUp = true)

            assertEquals(2, model.state.level)
            assertEquals(ClassLevel(wizard, 2), model.state.taken)
            assertEquals(listOf(BuilderStep.LevelClass, BuilderStep.Spells, BuilderStep.Recap), model.state.steps)
            assertEquals(BuilderStep.LevelClass, model.state.step)
            assertEquals(
                "the spells of the level, then any copied into the book",
                listOf("$wizard#spellbook:2", "$wizard#spellbook:copied"),
                model.state.choicesOf(BuilderStep.Spells).map { it.id.value },
            )

            model.onNext()
            model.pick(ChoiceTopic.Spellbook, "spell:alarm|xphb")
            assertEquals(emptySet<BuilderStep>(), model.state.incompleteSteps)
            model.onSave()

            assertEquals(2, saved().log?.characterLevel)
            assertEquals("Wizard", saved().names[EntryId(wizard)])
            assertEquals(
                "what the character wears is not touched",
                listOf("item:chosen on the sheet|xphb"),
                saved()
                    .log
                    ?.decisions
                    ?.filterIsInstance<Decision.Equip>()
                    ?.single()
                    ?.weaponIds,
            )
        }

    @Test
    fun aLevelLeavesTheRoleplayDetailsAlone() =
        runTest {
            val id = savedWizard()
            characters.updateProfile(id, CharacterProfile(age = "110"))
            characters.setPortrait(id, Portrait(byteArrayOf(1)))
            val model = builder(id, levelUp = true)
            assertFalse(BuilderStep.Roleplay in model.state.steps)
            model.onSave()

            assertEquals("110", saved().profile.age)
            assertEquals(Portrait(byteArrayOf(1)), characters.portraits[id])
        }

    @Test
    fun theRecapTellsWhatTheLevelChanged() =
        runTest {
            val model = builder(savedWizard(), levelUp = true)
            model.pick(ChoiceTopic.Spellbook, "spell:alarm|xphb")

            val recap = checkNotNull(model.state.recap)

            // d6 average 4, Con +2.
            assertEquals(Change(8, 14), recap.hitPoints)
            assertEquals(mapOf(1 to Change(2, 3)), recap.spellSlots)
            assertEquals(listOf("spell:alarm|xphb"), recap.spells.map { it.id.value })
            assertNull(recap.proficiencyBonus)
        }

    @Test
    fun hitPointsAreAverageRolledOrEnteredByHand() =
        runTest {
            val model = builder(savedWizard(), levelUp = true)
            val gain = {
                model.state.log
                    .gainAt(2)
                    ?.hitPoints
            }
            assertEquals(HitPointGain.Average, gain())

            model.onRollHitPoints()
            assertEquals(HitPointGain.Rolled(4), gain())
            repeat(5) { model.onAdjustHitPoints(1) }
            assertEquals("a d6 shows at most 6", HitPointGain.Rolled(6), gain())
            model.onHitPoints(HitPointGain.Average)
            assertEquals(HitPointGain.Average, gain())
        }

    @Test
    fun aClassWhosePrerequisitesAreNotMetIsExplained() =
        runTest {
            val model = builder(savedWizard(), levelUp = true)

            val items = model.state.levelClasses.associateBy { it.item.id.value }
            assertEquals(1, items.getValue(wizard).levels)
            val unmet = items.getValue(fighter).unmet.single()
            assertEquals("Fighter", unmet.className)
            assertEquals(listOf(mapOf(Ability.Strength to 13), mapOf(Ability.Dexterity to 13)), unmet.requirement.anyOf)
            assertFalse("a class without multiclass rules", "class:cleric|phb" in items)
        }

    @Test
    fun savingAndGoingOnKeepsTheLevelJustDecided() =
        runTest {
            val id = savedWizard()
            val model = builder(id, levelUp = true)
            model.pick(ChoiceTopic.Spellbook, "spell:alarm|xphb")

            model.onNextLevel()

            assertEquals(2, saved().log?.characterLevel)
            assertEquals(3, model.state.level)
            assertEquals(BuilderStep.LevelClass, model.state.step)
            assertNull("the screen stays open", model.state.savedId)
            assertTrue(BuilderStep.Subclass in model.state.steps)
            assertTrue(BuilderStep.Subclass in model.state.incompleteSteps)
        }

    /** A new wizard taken to level 4 without leaving the builder. */
    private fun wizardAtLevelFour(savedState: SavedStateHandle = SavedStateHandle()): BuilderViewModel {
        val model = builder(savedState = savedState)
        model.onSelectClass(EntryId(wizard))
        model.pick(ChoiceTopic.Spellbook, "spell:shield|xphb", "spell:sleep|xphb")
        model.onGainLevel()
        model.onNextLevel()
        model.onSelectSubclass(EntryId("subclass:evoker|wizard|xphb|xphb"))
        model.pick(ChoiceTopic.Spellbook, "spell:web|xphb")
        model.onNextLevel()
        return model
    }

    @Test
    fun aNewCharacterGoesOnToHigherLevelsBeforeItIsSaved() {
        val model = wizardAtLevelFour()

        assertEquals(4, model.state.level)
        assertTrue(characters.saved.value.isEmpty())
        assertEquals(
            listOf(BuilderStep.LevelClass, BuilderStep.Improvement, BuilderStep.Spells, BuilderStep.Recap),
            model.state.steps,
        )

        model.onLevelDone()
        assertNull(model.state.level)
        assertEquals(BuilderStep.Levels, model.state.step)
        assertTrue(BuilderStep.Levels in model.state.incompleteSteps)
        assertEquals(
            "level 1 only",
            1,
            model.state.choicesOf(BuilderStep.Spells).count {
                it.topic ==
                    ChoiceTopic.Spellbook
            },
        )
    }

    @Test
    fun anOpenDecisionOfASavedCharacterOpensWhereItIsTaken() =
        runTest {
            val model = wizardAtLevelFour()
            model.onLevelDone()
            model.onNameChange("Elminster")
            model.onSave()
            val log = checkNotNull(saved().log)
            val rules = loader.load(log, preferences.preferences.value.visibility)
            val pending = rules.evaluate(log).pending

            val start = startOf(pending.single { it is PendingDecision.AbilityScoreImprovement }, log, rules)
            assertEquals(BuilderStart(4, BuilderStep.Improvement), start)
            val opened = builder(saved().id, start = start)
            assertEquals(4, opened.state.level)
            assertEquals(BuilderStep.Improvement, opened.state.step)
            opened.onImproveAbility(Ability.Intelligence)
            opened.onSave()

            assertEquals(saved().id, opened.state.savedId)
            assertEquals(4, saved().log?.characterLevel)
            assertEquals(
                Improvement.Increase(mapOf(Ability.Intelligence to 2)),
                saved().log?.improvementAt(ClassLevel(wizard, 4)),
            )
            val species = builder(saved().id, start = startOf(PendingDecision.Species, log, rules))
            assertNull(species.state.level)
            assertEquals(BuilderStep.Species, species.state.step)
        }

    @Test
    fun anImprovementIsScoresOrAFeatWithItsChoices() {
        val model = wizardAtLevelFour()
        val slot = ClassLevel(wizard, 4)
        val improvement = {
            model.state.log.improvementAt(slot)
        }

        model.onImprovementMode(ImprovementMode.TwoPlusOnes)
        model.onImproveAbility(Ability.Intelligence)
        assertNull("one ability is not enough", improvement())
        model.onImproveAbility(Ability.Constitution)
        assertEquals(Improvement.Increase(mapOf(Ability.Intelligence to 1, Ability.Constitution to 1)), improvement())

        model.onImprovementMode(ImprovementMode.Feat)
        assertNull(improvement())
        val feats =
            model.state.rules.improvements
                .single()
                .feats
        assertEquals(setOf("feat:tough|xphb", "feat:athlete|xphb"), feats.map { it.value }.toSet())
        model.onSelectFeat("feat:athlete|xphb")
        val choice = model.state.choicesOf(BuilderStep.Improvement).single()
        model.onToggleOption(choice, "dex")

        assertEquals(
            Improvement.Feat(FeatureId("feat:athlete|xphb"), mapOf(choice.id to listOf("dex"))),
            improvement(),
        )
        assertEquals(
            Change(10, 11),
            model.state.recap
                ?.abilities
                ?.get(Ability.Dexterity),
        )
        assertFalse(BuilderStep.Improvement in model.state.incompleteSteps)
    }

    @Test
    fun anEarlierLevelStaysEditable() {
        val model = wizardAtLevelFour()

        model.onOpenLevel(3)
        assertEquals("subclass:evoker|wizard|xphb|xphb", model.state.subclassId)
        model.pick(ChoiceTopic.Spellbook, "spell:web|xphb")
        model.pick(ChoiceTopic.Spellbook, "spell:misty step|xphb")

        assertEquals(4, model.state.characterLevel)
        val spec =
            model.state
                .choicesOf(
                    BuilderStep.Spells,
                ).single { it.topic == ChoiceTopic.Spellbook && !it.optional }
        assertEquals(listOf("spell:misty step|xphb"), model.state.selections[spec.id])
        model.onNextLevel()
        assertEquals("the next level there is, not a new one", 4, model.state.level)
        assertEquals(4, model.state.characterLevel)
    }

    @Test
    fun anotherClassTakesAwayWhatTheLevelBroughtInTheOldOne() {
        val model = wizardAtLevelFour()
        model.onScoreMethod(AbilityScoreMethod.Manual)
        repeat(5) { model.onManualScore(Ability.Strength, 1) }
        repeat(5) { model.onManualScore(Ability.Intelligence, 1) }
        model.onImproveAbility(Ability.Intelligence)

        model.onSelectLevelClass(EntryId(fighter))

        assertEquals(ClassLevel(fighter, 1), model.state.taken)
        assertNull(model.state.log.improvementAt(ClassLevel(wizard, 4)))
        assertFalse(BuilderStep.Improvement in model.state.steps)
        assertEquals(emptyList<Any>(), model.state.evaluation?.problems)
    }

    @Test
    fun theLevelBeingDecidedSurvivesProcessDeath() {
        val savedState = SavedStateHandle()
        wizardAtLevelFour(savedState).onStep(BuilderStep.Improvement)

        val restored = builder(savedState = savedState)

        assertEquals(4, restored.state.level)
        assertEquals(BuilderStep.Improvement, restored.state.step)
        assertEquals(4, restored.state.characterLevel)
    }

    @Test
    fun takingTheLastLevelBackRestoresTheOneBefore() =
        runTest {
            val model = wizardAtLevelFour()
            model.onOpenLevel(3)
            // A 2nd-level spell prepared in place of a 1st-level one: only wizard level 3 allows it.
            val first =
                model.state.rules.choices
                    .single { it.id.value == "$wizard#spells:1" }
            model.onToggleOption(first, "spell:web|xphb")
            model.onLevelDone()
            model.onNameChange("Elminster")
            model.onSave()
            val actions = LevelActionsViewModel(saved().id, characters, preferences, loader, FakeLibrary())

            actions.onUndoLevel()
            assertEquals(3, saved().log?.characterLevel)
            assertEquals(listOf("spell:web|xphb"), saved().log?.selections?.get(first.id))

            actions.onUndoLevel()
            val log = checkNotNull(saved().log)
            assertEquals(2, log.characterLevel)
            assertNull(log.subclassOf(wizard))
            assertFalse(log.selections.keys.any { it.value == "$wizard#spellbook:3" })
            assertNull("the level 3 spell in the level 1 pick goes too", log.selections[first.id])

            repeat(3) { actions.onUndoLevel() }
            assertEquals("the first level stays", 1, saved().log?.characterLevel)
        }

    @Test
    fun changingTheFirstClassOfAHigherLevelCharacterKeepsItsLevels() {
        val model = wizardAtLevelFour()
        model.onLevelDone()

        model.onSelectClass(EntryId(fighter))

        assertEquals(
            List(4) { fighter },
            model.state.log.levels
                .map { it.classId },
        )
        assertNull(model.state.subclassId)
        assertEquals(emptyList<Any>(), model.state.evaluation?.problems)
    }
}
