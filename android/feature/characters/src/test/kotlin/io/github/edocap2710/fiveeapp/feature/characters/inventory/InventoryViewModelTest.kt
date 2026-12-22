package io.github.edocap2710.fiveeapp.feature.characters.inventory

import androidx.lifecycle.SavedStateHandle
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetLoader
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetItem
import io.github.edocap2710.fiveeapp.core.data.sheet.SheetSource
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.rules.AbilityScoreMethod
import io.github.edocap2710.fiveeapp.core.rules.AbilityScores
import io.github.edocap2710.fiveeapp.core.rules.AttackText
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Coins
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.InventoryLine
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.RulesProblem
import io.github.edocap2710.fiveeapp.core.rules.inventory
import io.github.edocap2710.fiveeapp.feature.characters.FakeCharacterRepository
import io.github.edocap2710.fiveeapp.feature.characters.FakeDetails
import io.github.edocap2710.fiveeapp.feature.characters.FakeLibrary
import io.github.edocap2710.fiveeapp.feature.characters.FakePreferences
import io.github.edocap2710.fiveeapp.feature.characters.FakeRulesSource
import io.github.edocap2710.fiveeapp.feature.characters.LevelActionsViewModel
import io.github.edocap2710.fiveeapp.feature.characters.builder.BuilderStart
import io.github.edocap2710.fiveeapp.feature.characters.builder.BuilderStep
import io.github.edocap2710.fiveeapp.feature.characters.builder.BuilderViewModel
import io.github.edocap2710.fiveeapp.feature.characters.builder.characterLevel
import io.github.edocap2710.fiveeapp.feature.characters.sheet.CharacterSheetViewModel
import io.github.edocap2710.fiveeapp.feature.characters.sheet.SheetUiState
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

/** The inventory and the attacks as the sheet changes them, and what the builder leaves alone. */
@OptIn(ExperimentalCoroutinesApi::class)
class InventoryViewModelTest {
    private object NoFacts : SheetSource {
        override suspend fun spellLevels(ids: Collection<EntryId>): Map<EntryId, Int> = emptyMap()

        override suspend fun headers(ids: Collection<EntryId>): Map<EntryId, Header> = emptyMap()

        override suspend fun sectionTitles(id: EntryId): List<String> = emptyList()
    }

    private val repository = FakeCharacterRepository()
    private val fighter = "class:fighter|xphb"
    private val mail = "item:chain mail|xphb"

    /** A fighter as version 1.2 saves it: the equipment picked, and what is worn of it. */
    private val log =
        CharacterLog(
            RulesEdition.Edition2024,
            listOf(
                Decision.SetAbilityScores(AbilityScoreMethod.StandardArray, AbilityScores.of(15, 14, 13, 8, 12, 10)),
                Decision.ChooseSpecies("race:orc|xphb"),
                Decision.GainClassLevel(fighter),
                Decision.MakeChoice(ChoiceId("$fighter#equipment:0"), listOf("A")),
                Decision.Equip(armorId = mail),
            ),
        )

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun TestScope.opened(
        log: CharacterLog = this@InventoryViewModelTest.log,
        id: Long? = null,
    ): CharacterSheetViewModel {
        val characterId = id ?: repository.create("Grom", log, mapOf(EntryId(fighter) to "Fighter"))
        val model =
            CharacterSheetViewModel(
                characterId,
                repository,
                FakePreferences(Edition.Modern),
                CharacterRulesLoader(FakeRulesSource()),
                FakeLibrary(),
                CharacterSheetLoader(NoFacts),
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect {} }
        return model
    }

    private val CharacterSheetViewModel.sheet get() = (uiState.value as SheetUiState.Ready).sheet

    private fun CharacterSheetViewModel.item(name: String): SheetItem = sheet.equipment.items.single { it.name == name }

    private suspend fun add(
        line: InventoryLine,
        id: Long = 1,
    ) = CharacterEditor(
        id,
        repository,
        FakePreferences(Edition.Modern),
        CharacterRulesLoader(FakeRulesSource()),
        FakeLibrary(),
    ).editInventory { it.add(line) }

    private val saved get() = repository.saved.value.getValue(1)

    @Test
    fun aCharacterOfVersion12StartsWithItsEquipment() =
        runTest {
            val model = opened()

            assertEquals(true, model.item("Chain Mail").inUse)
            assertEquals("16", model.sheet.armorClass.text)
            // Nothing is written until the player changes something.
            assertEquals(log, saved.log)
        }

    @Test
    fun whatIsWornChangesTheArmorClassAtOnce() =
        runTest {
            val model = opened()
            add(InventoryLine(0, "item:shield|xphb"))

            model.onToggleUse(model.item("Shield"))
            assertEquals("18", model.sheet.armorClass.text)

            model.onToggleUse(model.item("Chain Mail"))
            // 10 + Dexterity 14 + shield.
            assertEquals("14", model.sheet.armorClass.text)
            assertEquals("Shield", saved.names[EntryId("item:shield|xphb")])
            assertEquals("Chain Mail", saved.names[EntryId(mail)])
        }

    @Test
    fun aRemovedItemComesBackAsItWas() =
        runTest {
            val model = opened()
            add(InventoryLine(0, name = "Rope"))
            val before = model.sheet.equipment.items

            model.onRemoveItem(model.item("Chain Mail"))
            assertEquals(
                listOf("Rope"),
                model.sheet.equipment.items
                    .map { it.name },
            )
            assertEquals("12", model.sheet.armorClass.text)
            assertEquals("Chain Mail", model.removed.value?.name)

            model.onUndoRemove()
            assertEquals(before, model.sheet.equipment.items)
            assertEquals("16", model.sheet.armorClass.text)
            assertNull(model.removed.value)
        }

    @Test
    fun quantityNameAndNotesAreEdited() =
        runTest {
            val model = opened()

            model.onEditItem(model.item("Chain Mail"), ItemText("Father's mail", 2, "Dented"))
            val mail = model.item("Father's mail")
            assertEquals(2 to "Dented", mail.quantity to mail.notes)

            // Clearing the name goes back to the entry's.
            model.onEditItem(mail, ItemText("", 1))
            assertNull(
                saved.log
                    ?.inventory
                    ?.lines
                    ?.single()
                    ?.name,
            )
            assertEquals(1, model.item("Chain Mail").quantity)
        }

    @Test
    fun attuningTakesTheItemInUseAndPuttingItAwayFreesTheHand() =
        runTest {
            val model = opened()
            add(InventoryLine(0, name = "Crown"))
            add(InventoryLine(0, "item:longsword|xphb"))

            model.onToggleAttuned(model.item("Crown"))
            assertEquals(true to true, model.item("Crown").run { attuned to inUse })
            assertEquals(1, model.sheet.equipment.attuned)

            model.onToggleOffHand(model.item("Longsword"))
            assertEquals(listOf(true), model.sheet.attacks.map { it.offHand })
            model.onToggleUse(model.item("Longsword"))
            assertEquals(false to false, model.item("Longsword").run { inUse to offHand })
        }

    @Test
    fun coinsAreKept() =
        runTest {
            val model = opened()

            model.onCoins(Coins(platinum = 2, electrum = 1))

            assertEquals(Coins(platinum = 2, electrum = 1), model.sheet.equipment.coins)
        }

    @Test
    fun wearingTooMuchIsAProblemNotAnObstacle() =
        runTest {
            val model = opened()
            add(InventoryLine(0, mail, inUse = true))

            val state = model.uiState.value as SheetUiState.Ready
            assertEquals(listOf(RulesProblem.SeveralArmors(2)), state.problems)
            assertEquals("16", state.sheet.armorClass.text)
        }

    // Attacks

    @Test
    fun anAttackIsCorrectedAndGivenBackToTheRules() =
        runTest {
            val model = opened()
            add(InventoryLine(0, "item:longsword|xphb", inUse = true))
            val sword = model.sheet.attacks.single()
            assertEquals("+4", sword.attackBonus)

            model.onWriteAttack(sword, attackText(listOf("Longsword", "+6", "1d8+2", "slashing", ""), sword))
            val corrected = model.sheet.attacks.single()
            // Only what differs is stored, so the damage still follows the rules.
            assertEquals(AttackText(toHit = "+6"), corrected.correction)
            assertEquals("+6" to "1d8+2", corrected.attackBonus to corrected.damage)

            model.onWriteAttack(corrected, null)
            assertEquals(sword, model.sheet.attacks.single())
            assertEquals(0, saved.log!!.decisions.count { it is Decision.SetAttacks })
        }

    @Test
    fun attacksAreAddedChangedAndRemoved() =
        runTest {
            val model = opened()

            model.onWriteAttack(null, AttackText("Claws", "+5", "1d6+3"))
            model.onWriteAttack(null, AttackText("Bite", "+5", "1d8+3"))
            model.onWriteAttack(model.sheet.attacks.first(), AttackText("Talons", "+5", "1d6+3"))
            assertEquals(listOf("Talons", "Bite"), model.sheet.attacks.map { it.name })

            model.onWriteAttack(model.sheet.attacks.first(), null)
            assertEquals(listOf("Bite"), model.sheet.attacks.map { it.name })
        }

    // What the builder leaves alone

    private fun builder(
        levelUp: Boolean = false,
        start: BuilderStart? = null,
    ): BuilderViewModel {
        val source = FakeRulesSource()
        return BuilderViewModel(
            characterId = 1,
            levelUp = levelUp,
            start = start,
            characters = repository,
            preferences = FakePreferences(Edition.Modern),
            loader = CharacterRulesLoader(source),
            library = FakeLibrary(),
            source = source,
            savedState = SavedStateHandle(),
            detailsSources = FakeDetails.sources,
            drafting = FakeDetails.drafting,
        )
    }

    @Test
    fun editingTheCharacterKeepsTheInventory() =
        runTest {
            opened()
            add(InventoryLine(0, "item:shield|xphb", inUse = true))
            val kept = saved.log?.inventory

            val builder = builder()
            val equipment =
                builder.uiState.value.rules.choices
                    .first { it.topic == ChoiceTopic.EquipmentOption }
            builder.onToggleOption(equipment, "B")
            builder.onSave()

            assertNotNull(kept)
            assertEquals(kept, saved.log?.inventory)
            assertEquals(0, saved.log!!.decisions.count { it is Decision.Equip })
        }

    @Test
    fun untilItIsChangedTheInventoryFollowsTheStartingEquipment() =
        runTest {
            val model = opened()

            val builder = builder()
            val equipment =
                builder.uiState.value.rules.choices
                    .first { it.topic == ChoiceTopic.EquipmentOption }
            builder.onToggleOption(equipment, "B")
            builder.onSave()

            assertEquals(emptyList<SheetItem>(), model.sheet.equipment.items)
            assertEquals(Coins(gold = 155), model.sheet.equipment.coins)
        }

    @Test
    fun aLevelGainedAndTakenBackKeepsTheInventory() =
        runTest {
            val model = opened()
            add(InventoryLine(0, "item:shield|xphb", inUse = true))
            model.onCoins(Coins(gold = 7))
            val kept = saved.log?.inventory

            val builder = builder(levelUp = true)
            builder.onStep(BuilderStep.Recap)
            builder.onSave()
            assertEquals(2, saved.log?.characterLevel)
            assertEquals(kept, saved.log?.inventory)

            LevelActionsViewModel(
                1,
                repository,
                FakePreferences(Edition.Modern),
                CharacterRulesLoader(FakeRulesSource()),
                FakeLibrary(),
            ).onUndoLevel()
            assertEquals(1, saved.log?.characterLevel)
            assertEquals(kept, saved.log?.inventory)
            assertEquals("Shield", saved.names[EntryId("item:shield|xphb")])
        }

    // The dialogs

    @Test
    fun anItemByHandNeedsANameAndAWeightThatIsANumber() {
        assertEquals(false, ItemText("", 1).isValid)
        assertEquals(false, ItemText("Idol", 0).isValid)
        assertEquals(false, ItemText("Idol", 1, weight = "heavy").isValid)
        assertEquals(2.5, ItemText("Idol", 1, weight = "2,5").pounds)
        assertEquals(true, ItemText("Idol", 1, weight = "2,5").isValid)
    }

    @Test
    fun anEmptyCoinFieldIsNoCoin() {
        assertEquals(listOf(0, 12, null, null), listOf("", " 12", "-1", "x").map(::parseCoins))
    }

    @Test
    fun aDialogIsFoundAgainByItsId() {
        val dialogs =
            listOf(
                InventoryDialog.Item(3),
                InventoryDialog.Money,
                InventoryDialog.NewAttack,
                InventoryDialog.Attack("item:longsword|xphb#off-hand"),
            )
        assertEquals(dialogs, dialogs.map { InventoryDialog.of(it.id) })
    }
}
