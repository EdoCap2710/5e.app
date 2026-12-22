package io.github.edocap2710.fiveeapp.feature.characters.builder

import androidx.lifecycle.SavedStateHandle
import io.github.edocap2710.fiveeapp.core.data.explain.EntryDigest
import io.github.edocap2710.fiveeapp.core.data.explain.EntryPart
import io.github.edocap2710.fiveeapp.core.data.explain.EntryText
import io.github.edocap2710.fiveeapp.core.data.explain.ExplanationSource
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRules
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceOption
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceSpec
import io.github.edocap2710.fiveeapp.core.data.rules.ChoiceTopic
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.Kind
import io.github.edocap2710.fiveeapp.core.model.header.Header
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.ChoiceId
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.feature.characters.FakeCharacterRepository
import io.github.edocap2710.fiveeapp.feature.characters.FakeDetails
import io.github.edocap2710.fiveeapp.feature.characters.FakeLibrary
import io.github.edocap2710.fiveeapp.feature.characters.FakePreferences
import io.github.edocap2710.fiveeapp.feature.characters.FakeRulesSource
import io.github.edocap2710.fiveeapp.feature.characters.readable
import kotlinx.coroutines.CompletableDeferred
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

/** Explains everything but what is in [silent], noting what it was asked; [gate] holds the digests back. */
private class FakeExplanationSource(
    private val silent: Set<EntryPart> = emptySet(),
) : ExplanationSource {
    val digested = mutableListOf<List<EntryPart>>()
    val read = mutableListOf<EntryPart>()
    var gate: CompletableDeferred<Unit>? = null

    override suspend fun digests(parts: Collection<EntryPart>): Map<EntryPart, EntryDigest> {
        digested += parts.toList()
        gate?.await()
        return (parts - silent).associateWith { EntryDigest(summary = "What ${it.id.value} does.") }
    }

    override suspend fun text(part: EntryPart): EntryText {
        read += part
        return EntryText(Kind.Feat, Header.Empty, emptyList())
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
class ExplanationsTest {
    private val source = FakeExplanationSource()
    private val orc = EntryPart(EntryId("race:orc|xphb"))
    private val soldier = EntryPart(EntryId("background:soldier|xphb"))
    private val savageAttacker = EntryPart(EntryId("feat:savage attacker|xphb"))

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(edition: Edition = Edition.Modern): BuilderViewModel {
        val rules = FakeRulesSource()
        return BuilderViewModel(
            characterId = null,
            levelUp = false,
            start = null,
            FakeCharacterRepository(),
            FakePreferences(edition),
            CharacterRulesLoader(rules),
            FakeLibrary(),
            rules,
            SavedStateHandle(),
            FakeDetails.sources,
            FakeDetails.drafting,
            explanations = source,
        )
    }

    private val BuilderViewModel.state get() = uiState.value

    @Test
    fun theStepOnScreenIsReadFirstThenTheNextOneAndNoOther() {
        val model = viewModel()
        model.onStep(BuilderStep.Class)
        assertTrue(orc in model.state.explanations.digests)
        assertFalse(soldier in model.state.explanations.digests)

        model.onStep(BuilderStep.Species)
        assertTrue(soldier in model.state.explanations.digests)
        // Once each, and no text until a row asks for it.
        val asked = source.digested.flatten()
        assertEquals(asked.distinct(), asked)
        assertEquals(emptyList<EntryPart>(), source.read)
    }

    @Test
    fun aRowWaitsForItsDigestAndTheStepPlayersGoToComesFirst() {
        val model = viewModel()
        val gate = CompletableDeferred<Unit>()
        source.gate = gate
        val row = { model.state.explanation("row", soldier) }
        model.onStep(BuilderStep.Background)
        assertTrue(row().waiting)
        assertTrue(soldier in source.digested.last())

        gate.complete(Unit)
        assertFalse(row().waiting)
        assertEquals("What background:soldier|xphb does.", row().digest?.summary)
    }

    @Test
    fun theTextIsReadWhenItsRowOpensAndOnlyOnce() {
        val model = viewModel()
        model.onStep(BuilderStep.Species)
        model.onToggleText("row", orc)
        assertTrue(model.state.explanation("row", orc).open)
        assertTrue(model.state.explanation("row", orc).textRead)
        // The same entry in another list keeps to itself.
        assertFalse(model.state.explanation("other", orc).open)

        model.onToggleText("row", orc)
        assertFalse(model.state.explanation("row", orc).open)
        model.onToggleText("row", orc)
        assertEquals(listOf(orc), source.read)

        model.onStep(BuilderStep.Background)
        assertFalse(model.state.explanation("row", orc).open)
    }

    @Test
    fun theFeatOfTheBackgroundIsNamedAndReadAtOnce() {
        val model = viewModel()
        model.onStep(BuilderStep.Background)
        assertEquals(emptyList<EntryId>(), model.state.backgroundFeats)

        model.onSelectBackground(soldier.id)
        assertEquals(listOf(savageAttacker.id), model.state.backgroundFeats)
        assertEquals(listOf(savageAttacker), source.read)
        val row = { model.state.explanation("received", savageAttacker, opened = true) }
        assertTrue(row().open && row().textRead)
        assertEquals("What feat:savage attacker|xphb does.", row().digest?.summary)
        assertEquals("Soldier", model.state.sourceOf(savageAttacker.id))

        model.onToggleText("received", savageAttacker)
        assertFalse(row().open)
    }

    @Test
    fun whatAnEditBringsUpIsExplainedFromItsFirstFrame() {
        val model = viewModel(Edition.Classic)
        model.onStep(BuilderStep.Class)
        val gate = CompletableDeferred<Unit>()
        source.gate = gate
        val life = EntryPart(EntryId("subclass:life|cleric|phb|phb"))
        model.onSelectClass(EntryId("class:cleric|phb"))
        assertTrue(life in source.digested.last())
        assertEquals(emptyList<PickItem>(), model.state.subclasses)

        gate.complete(Unit)
        assertEquals(listOf(life.id), model.state.subclasses.map { it.id })
        assertFalse(model.state.explanation("row", life).waiting)
    }

    @Test
    fun aSpellRowHasItsOwnWordsAndOnlyItsTextIsRead() {
        val model = viewModel()
        model.onSelectClass(EntryId("class:wizard|xphb"))
        model.onStep(BuilderStep.Spells)
        assertTrue(model.state.choicesOf(BuilderStep.Spells).isNotEmpty())
        assertTrue(source.digested.flatten().none { it.id.kind == Kind.Spell })
        assertFalse(model.state.explanation("row", EntryPart(EntryId("spell:light|xphb"))).waiting)
    }

    @Test
    fun aLongListFoldsAgainWhenItsLastPickIsMade() {
        val model = viewModel()
        model.onSelectClass(EntryId("class:wizard|xphb"))
        val cantrips =
            model.state.rules.choices.first {
                it.topic == ChoiceTopic.Cantrips ||
                    it.topic == ChoiceTopic.ClassSpells
            }
        val view = { model.state.lists[cantrips.id.value] }
        model.onFilterOptions(cantrips.id.value, "l")
        model.onShowAllOptions(cantrips.id.value)
        assertEquals(OptionListView(filter = "l", showAll = true), view())
        cantrips.options.take(cantrips.count).forEach { model.onToggleOption(cantrips, it.value) }
        assertEquals(0, model.state.remaining(cantrips.id))
        assertEquals(OptionListView(filter = "l"), view())
    }

    // The lists of a step, from its state alone

    private fun spec(
        id: String,
        source: String,
        topic: ChoiceTopic,
        options: List<ChoiceOption>,
    ) = ChoiceSpec(ChoiceId("$id#x"), topic, 1, options, EntryId(source), "Source")

    private fun stateWith(
        vararg specs: ChoiceSpec,
        log: CharacterLog = CharacterLog(RulesEdition.Edition2024),
    ) = BuilderUiState(loading = false, rules = CharacterRules.Empty.copy(choices = specs.toList()), log = log)

    private fun entries(
        kind: String,
        count: Int,
    ) = List(count) { ChoiceOption("$kind:$it|xphb", "Option $it", EntryId("$kind:$it|xphb")) }

    private fun BuilderUiState.items() = choiceItems(rules.choices) { it.name.orEmpty() }

    @Test
    fun aFeatIsExplainedOnceBeforeTheChoicesItOpens() {
        val feat = "feat:magic initiate; wizard|xphb"
        val cantrips = spec("$feat#cantrips", feat, ChoiceTopic.Cantrips, entries("spell", 2))
        val spell = spec("$feat#spell", feat, ChoiceTopic.Spells, entries("spell", 3))
        val own = spec("class:wizard|xphb", "class:wizard|xphb", ChoiceTopic.Skills, listOf(ChoiceOption("arcana")))
        val items =
            stateWith(
                own,
                cantrips.copy(id = ChoiceId("$feat#a")),
                spell.copy(id = ChoiceId("$feat#b")),
            ).items()
        assertEquals(1, items.count { it is ChoiceItem.Giver })
        assertEquals("$feat#a", items.first { it is ChoiceItem.Giver }.group)
        assertEquals(items.size, items.map { it.key }.distinct().size)
        // Skills are words: one card, no rows.
        assertEquals(2, items.count { it.group == own.id.value })
    }

    @Test
    fun theOptionsOfAFeatureAreRowsWhenItsTextExplainsThem() {
        val feature = "classfeature:divine order|cleric|xphb|1|xphb"
        val options = listOf("Protector", "Thaumaturge").map { ChoiceOption(it, it) }
        val order = spec(feature, "class:cleric|xphb", ChoiceTopic.FeatureOption, options)
        val protector = EntryPart(EntryId(feature), "Protector")
        assertEquals(protector, order.partOf(options.first()))
        val state = stateWith(order)
        val parts = options.map { checkNotNull(order.partOf(it)) }
        val known = { digest: EntryDigest? ->
            state.copy(explanations = Explanations(digests = parts.associateWith { digest }))
        }
        assertEquals(2, known(EntryDigest("Trained for battle.")).items().count { it is ChoiceItem.Option })
        // Damage types and colours of dragons have no text of their own.
        assertEquals(0, known(null).items().count { it is ChoiceItem.Option })
        // The app names the creature types of a ranger itself.
        assertNull(order.partOf(ChoiceOption("beast", "beast")))
    }

    @Test
    fun aFoldedListShowsItsPicks() {
        val feats = spec("race:human|xphb", "race:human|xphb", ChoiceTopic.Feats, entries("feat", 20))
        val picked = feats.options[7].value
        val log = CharacterLog(RulesEdition.Edition2024, listOf(Decision.MakeChoice(feats.id, listOf(picked))))
        val folded = stateWith(feats, log = log)
        val rows = { state: BuilderUiState ->
            state.items().filterIsInstance<ChoiceItem.Option>().map { it.option.value }
        }
        assertEquals(listOf(picked), rows(folded))
        assertTrue((folded.items().last() as ChoiceItem.Foot).hasMore)
        val view = { change: OptionListView -> folded.copy(lists = mapOf(feats.id.value to change)) }
        assertEquals(20, rows(view(OptionListView(showAll = true))).size)
        assertEquals(
            listOf(picked, "feat:15|xphb"),
            rows(view(OptionListView(filter = "option 15", showAll = true))),
        )
    }

    @Test
    fun theNameOfAVersionReadsNaturally() {
        assertEquals("Magic Initiate (Wizard)", "Magic Initiate; Wizard".readable())
        assertEquals("Alert", "Alert".readable())
        assertEquals("Elf (Zendikar; Joraga Nation)", "Elf (Zendikar; Joraga Nation)".readable())
    }
}
