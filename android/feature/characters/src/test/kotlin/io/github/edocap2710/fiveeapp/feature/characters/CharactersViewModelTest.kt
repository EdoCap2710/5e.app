package io.github.edocap2710.fiveeapp.feature.characters

import io.github.edocap2710.fiveeapp.core.data.character.CharacterDocument
import io.github.edocap2710.fiveeapp.core.data.character.CharacterDraft
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.feature.characters.builder.DraftSaving
import kotlinx.coroutines.CoroutineScope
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
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CharactersViewModelTest {
    private val repository = FakeCharacterRepository()
    private val drafts = FakeDetails.CharactersDrafts()
    private val log =
        CharacterLog(
            RulesEdition.Edition2024,
            listOf(Decision.ChooseSpecies("race:orc|xphb"), Decision.GainClassLevel("class:fighter|xphb")),
        )
    private val names = mapOf(EntryId("race:orc|xphb") to "Orc", EntryId("class:fighter|xphb") to "Fighter")

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun TestScope.collecting(): CharactersViewModel {
        val model =
            CharactersViewModel(
                repository,
                DraftSaving(drafts, drafts.details, CoroutineScope(Dispatchers.Unconfined)),
            )
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect {} }
        return model
    }

    private fun draft(key: String) = CharacterDraft(key, "", CharacterDocument.of(log, names), "Species")

    @Test
    fun aCharacterLeftInTheBuilderIsListed() =
        runTest {
            drafts.write(draft("a"))

            val state = collecting().uiState.value

            assertEquals(
                listOf(DraftRow("a", "", "Orc", listOf("Fighter" to 1), RulesEdition.Edition2024)),
                state.drafts,
            )
        }

    @Test
    fun aDeletedDraftComesBackWhenUndoneAndGoesOtherwise() =
        runTest {
            drafts.write(draft("a"))
            val model = collecting()

            model.onDeleteDraft("a")
            assertEquals(emptyList<DraftRow>(), model.uiState.value.drafts)
            assertEquals(true, model.uiState.value.draftDeleted)
            model.onUndoDelete()
            assertEquals(
                listOf("a"),
                model.uiState.value.drafts
                    .map { it.key },
            )

            model.onDeleteDraft("a")
            model.onUndoDismissed()
            assertEquals(false, model.uiState.value.draftDeleted)
            assertEquals(emptyMap<String, CharacterDraft>(), drafts.kept.value)
        }

    @Test
    fun aRowShowsSpeciesClassLevelAndEdition() =
        runTest {
            repository.create("Grom", log, names)

            val row =
                collecting()
                    .uiState.value.characters
                    .single()

            assertEquals(CharacterRow(1, "Grom", "Orc", listOf("Fighter" to 1), RulesEdition.Edition2024), row)
        }

    @Test
    fun anEntryWithoutASavedNameIsNamedAfterItsId() =
        runTest {
            repository.create("Grom", log, emptyMap())

            val row =
                collecting()
                    .uiState.value.characters
                    .single()

            assertEquals("Orc" to listOf("Fighter" to 1), row.species to row.classes)
        }

    @Test
    fun aDeletedCharacterComesBackOnUndo() =
        runTest {
            val id = repository.create("Grom", log, names)
            val model = collecting()

            model.onDelete(id)
            assertEquals(0, model.uiState.value.characters.size)
            assertEquals(
                "Grom",
                model.uiState.value.deleted
                    ?.name,
            )

            model.onUndoDelete()
            assertEquals(1, model.uiState.value.characters.size)
            assertNull(model.uiState.value.deleted)
        }

    @Test
    fun aBlankNameKeepsTheRenameDialogOpen() =
        runTest {
            repository.create("Grom", log, names)
            val model = collecting()
            model.onRename(
                model.uiState.value.characters
                    .single(),
            )

            model.onConfirmRename(" ")
            assertEquals(CharactersDialog.Rename(1, "Grom"), model.uiState.value.dialog)

            model.onConfirmRename("Grommash")
            assertEquals(CharactersDialog.None, model.uiState.value.dialog)
            val renamed =
                model.uiState.value.characters
                    .single()
            assertEquals("Grommash", renamed.name)
        }
}
