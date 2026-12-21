package io.github.edocap2710.fiveeapp.feature.characters.inventory

import androidx.lifecycle.SavedStateHandle
import io.github.edocap2710.fiveeapp.core.data.rules.CharacterRulesLoader
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.CharacterBooks
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Inventory
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.rules.inventory
import io.github.edocap2710.fiveeapp.core.ui.books.BookChange
import io.github.edocap2710.fiveeapp.feature.characters.FakeCharacterRepository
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ItemPickerViewModelTest {
    private val characters = FakeCharacterRepository()
    private val items = FakeItems(listOf("Shield", "+1 Shield", "Torch", "Rope"))
    private val savedState = SavedStateHandle()
    private val library = FakeLibrary(FakeLibrary.books)

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private suspend fun model(edition: RulesEdition = RulesEdition.Edition2024): ItemPickerViewModel {
        if (characters.saved.value.isEmpty()) characters.create("Grom", CharacterLog(edition), emptyMap())
        return ItemPickerViewModel(
            characterId = 1,
            characters = characters,
            entries = items,
            preferences = FakePreferences(Edition.Modern),
            rulesLoader = CharacterRulesLoader(FakeRulesSource()),
            library = library,
            savedState = savedState,
            pageSize = 3,
        )
    }

    private val inventory: Inventory? get() =
        characters.saved.value
            .getValue(1)
            .log
            ?.inventory

    private val ItemPickerViewModel.state get() = uiState.value

    @Test
    fun itemsComeInPages() =
        runTest {
            val model = model()
            assertEquals(3 to false, model.state.items.size to model.state.endReached)

            model.onLoadMore()
            assertEquals(4 to true, model.state.items.size to model.state.endReached)
            assertEquals(4, model.state.matchCount)
        }

    @Test
    fun theListFollowsTheEditionOfTheCharacterAndHoldsNoTemplates() =
        runTest {
            model(RulesEdition.Edition2014)

            val (filter, visibility) = items.requests.last()
            assertEquals(Edition.Classic, visibility.edition)
            assertEquals(setOf("base", "item", "group", "variant"), filter.values["origin"])
        }

    @Test
    fun theNameAndTheFiltersNarrowTheListAndSurviveTheProcess() =
        runTest {
            val model = model()
            model.onQuery("shield")
            model.onToggleValue("rarity", "rare")

            assertEquals(listOf("Shield", "+1 Shield"), model.state.items.map { it.name })
            assertEquals(setOf("rarity"), model.state.filter.activeKeys)
            val again = model()
            assertEquals("shield", again.state.query)
            assertEquals(setOf("rarity"), again.state.filter.activeKeys)

            again.onClearAll()
            assertEquals("shield" to true, again.state.query to again.state.filter.isEmpty)
        }

    @Test
    fun aTapAddsTheItemAndCanBeUndone() =
        runTest {
            val model = model()
            val (shield, better) = model.state.items

            model.onAdd(shield)
            model.onAdd(shield)
            model.onAdd(better)
            assertEquals(
                mapOf(EntryId("item:shield|xphb") to 2, EntryId("item:+1 shield|xphb") to 1),
                model.state.carried,
            )
            assertEquals("+1 Shield", model.state.added?.name)

            model.onUndo()
            assertEquals(mapOf(EntryId("item:shield|xphb") to 2), model.state.carried)
            assertNull(model.state.added)
        }

    @Test
    fun aTapAddsTheChosenAmount() =
        runTest {
            val model = model()
            val shield = model.state.items.first()

            model.onAmount(10)
            model.onAdd(shield)
            model.onAdd(shield)
            assertEquals(mapOf(shield.id to 20), model.state.carried)
            assertEquals(10, model.state.added?.quantity)

            model.onUndo()
            assertEquals(mapOf(shield.id to 10), model.state.carried)
            assertEquals("the amount survives the process", 10, model().state.amount)
        }

    @Test
    fun theBooksAreThoseOfTheCharacter() =
        runTest {
            val model = model()

            model.onBooks(BookChange.Toggle("EFA", false))

            assertEquals(
                CharacterBooks(sources = setOf("XPHB")),
                characters.saved.value
                    .getValue(1)
                    .log
                    ?.books,
            )
            assertEquals(1 to 2, model.state.shelf?.let { it.enabledCount to it.totalCount })
            assertTrue(
                "EFA" in
                    items.requests
                        .last()
                        .second.disabledSources,
            )
        }

    @Test
    fun somethingWrittenByHandIsAddedToo() =
        runTest {
            val model = model()

            model.onAddByHand(ItemText(" ", 1))
            assertNull(inventory)

            model.onAddByHand(ItemText(" Idol ", 2, "Hums", "1.5", attuned = true))
            val line = checkNotNull(inventory).lines.single()
            assertEquals(
                listOf("Idol", 2, "Hums", 1.5, true),
                line.run { listOf(name, quantity, notes, weight, attuned) },
            )
        }
}
