package io.github.edocap2710.fiveeapp.feature.characters.sheet

import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetLoader
import io.github.edocap2710.fiveeapp.core.data.sheet.ResourceKind
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetNumber
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSource
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.rules.Ability
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.PendingDecision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem
import io.github.edocap2710.fiveeapp.core.rules.Skill
import io.github.edocap2710.fiveeapp.core.rules.StatKey
import io.github.edocap2710.fiveeapp.feature.characters.FakeCharacterRepository
import io.github.edocap2710.fiveeapp.feature.characters.FakeLibrary
import io.github.edocap2710.fiveeapp.feature.characters.FakePreferences
import io.github.edocap2710.fiveeapp.feature.characters.FakeRulesSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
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
class CharacterSheetViewModelTest {
    private object NoFacts : SheetSource {
        override suspend fun spellLevels(ids: Collection<EntryId>): Map<EntryId, Int> = emptyMap()

        override suspend fun headers(ids: Collection<EntryId>): Map<EntryId, Header> = emptyMap()

        override suspend fun sectionTitles(id: EntryId): List<String> = emptyList()
    }

    private val repository = FakeCharacterRepository()
    private val fighter = "class:fighter|xphb"
    private val names = mapOf(EntryId(fighter) to "Fighter")
    private val log =
        CharacterLog(
            RulesEdition.Edition2024,
            listOf(
                Decision.SetAbilityScores(AbilityScoreMethod.StandardArray, AbilityScores.of(15, 14, 13, 8, 12, 10)),
                Decision.ChooseSpecies("race:orc|xphb"),
                Decision.GainClassLevel(fighter),
                Decision.Equip(armorId = "item:chain mail|xphb"),
            ),
        )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun TestScope.opened(
        log: CharacterLog,
        id: Long? = null,
    ): CharacterSheetViewModel {
        val characterId = id ?: repository.create("Grom", log, names)
        val model =
            CharacterSheetViewModel(
                characterId,
                repository,
                FakePreferences(Edition.Classic),
                CharacterRulesLoader(FakeRulesSource()),
                FakeLibrary(),
                CharacterSheetLoader(NoFacts),
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect {} }
        return model
    }

    private val CharacterSheetViewModel.ready get() = uiState.value as SheetUiState.Ready

    private fun savedOverrides(): List<Decision.Override> =
        repository.saved.value
            .getValue(1)
            .log!!
            .decisions
            .filterIsInstance<Decision.Override>()

    @Test
    fun usesAreSpentAndComeBackWithARestThatCanBeUndone() =
        runTest(UnconfinedTestDispatcher()) {
            val model = opened(log)
            val hitDie =
                model.ready.sheet.resources
                    .single { it.kind == ResourceKind.HitDice }

            model.onUse(hitDie, -1)
            assertEquals(0, hitDie.left(model.ready.spent))
            // There is nothing left to spend.
            model.onUse(hitDie, -1)
            assertEquals(mapOf(hitDie.key to 1), model.ready.spent)

            model.onRest(Rest.Short)
            assertEquals(0, hitDie.left(model.ready.spent))
            model.onRest(Rest.Long)
            assertEquals(1, hitDie.left(model.ready.spent))
            assertEquals(Rest.Long, model.rested.value?.rest)

            model.onUndoRest()
            assertEquals(0, hitDie.left(model.ready.spent))
            assertNull(model.rested.value)

            model.onSetLeft(hitDie, 7)
            assertEquals(emptyMap<String, Int>(), model.ready.spent)
        }

    @Test
    fun aSavedCharacterShowsItsSheet() =
        runTest {
            val sheet = opened(log).ready.sheet

            assertEquals("Grom", sheet.name)
            // The character's own edition counts, not the one of the settings.
            assertEquals(RulesEdition.Edition2024, sheet.edition)
            assertEquals("16", sheet.armorClass.text)
            // d10 + Constitution 13.
            assertEquals("11", sheet.hitPoints.text)
        }

    @Test
    fun whatIsStillOpenIsListed() =
        runTest {
            val state = opened(log + Decision.GainClassLevel(fighter) + Decision.GainClassLevel(fighter)).ready

            assertTrue(PendingDecision.Background in state.pending)
            assertTrue(PendingDecision.Subclass(fighter) in state.pending)
            assertEquals(emptyList<RulesProblem>(), state.problems)
        }

    @Test
    fun aCorrectionIsSavedWithTheCharacterAndKeepsTheComputedNumber() =
        runTest {
            val model = opened(log)

            model.onCorrect(mapOf(StatKey.ArmorClass to 18))

            assertEquals(listOf(Decision.Override(StatKey.ArmorClass, 18)), savedOverrides())
            val armorClass = model.ready.sheet.armorClass
            assertTrue(armorClass.isOverridden)
            assertEquals("18" to "16", armorClass.text to armorClass.computedText)
            val saved = repository.saved.value.getValue(1)
            assertEquals(names, saved.names.filterKeys { it in names })
        }

    @Test
    fun aSecondCorrectionReplacesTheFirst() =
        runTest {
            val model = opened(log)

            model.onCorrect(mapOf(StatKey.ArmorClass to 18, StatKey.Speed to 40))
            model.onCorrect(mapOf(StatKey.ArmorClass to 19))

            assertEquals(
                setOf(Decision.Override(StatKey.Speed, 40), Decision.Override(StatKey.ArmorClass, 19)),
                savedOverrides().toSet(),
            )
        }

    @Test
    fun restoringANumberLeavesNoTraceInTheLog() =
        runTest {
            val model = opened(log)
            model.onCorrect(mapOf(StatKey.ArmorClass to 18))

            model.onCorrect(mapOf(StatKey.ArmorClass to null))

            assertEquals(
                log,
                repository.saved.value
                    .getValue(1)
                    .log,
            )
            assertFalse(model.ready.sheet.armorClass.isOverridden)
        }

    @Test
    fun correctingAnAbilityChangesWhatDependsOnIt() =
        runTest {
            val model = opened(log)

            model.onCorrect(mapOf(StatKey.AbilityScore(Ability.Constitution) to 20))

            assertEquals("15", model.ready.sheet.hitPoints.text)
        }

    @Test
    fun aDeletedOrUnreadableCharacterIsUnavailable() =
        runTest {
            assertEquals(SheetUiState.Unavailable, opened(log, id = 7).uiState.value)

            val model = opened(log)
            repository.delete(1)
            assertEquals(SheetUiState.Unavailable, model.uiState.value)
        }

    // The correction dialog

    private fun number(
        key: StatKey,
        computed: Int,
        override: Int? = null,
    ) = SheetNumber(key, override ?: computed, computed, override != null, signed = false)

    @Test
    fun onlyChangedNumbersAreCorrected() {
        val armorClass = number(StatKey.ArmorClass, 16)
        val hitPoints = number(StatKey.MaxHitPoints, 12)

        val result = corrections(listOf(armorClass, hitPoints), mapOf(armorClass.key to "18", hitPoints.key to "12"))

        assertEquals(mapOf<StatKey, Int?>(StatKey.ArmorClass to 18), result)
    }

    @Test
    fun theComputedNumberRemovesTheCorrection() {
        val armorClass = number(StatKey.ArmorClass, 16, override = 18)

        assertEquals(mapOf(StatKey.ArmorClass to null), corrections(listOf(armorClass), mapOf(armorClass.key to "16")))
        assertEquals(emptyMap<StatKey, Int?>(), corrections(listOf(armorClass), emptyMap()))
    }

    @Test
    fun aCorrectionMustBeANumberThatMakesSense() {
        val stealth = StatKey.SkillBonus(Skill.Stealth)

        assertEquals(-1, parseCorrection("−1", stealth))
        assertEquals(7, parseCorrection("+7 ", stealth))
        assertNull(parseCorrection("", stealth))
        assertNull(parseCorrection("-1", StatKey.ArmorClass))
        assertNull(parseCorrection("31", StatKey.AbilityScore(Ability.Strength)))
        assertNull(corrections(listOf(number(StatKey.ArmorClass, 16)), mapOf(StatKey.ArmorClass to "x")))
    }
}
