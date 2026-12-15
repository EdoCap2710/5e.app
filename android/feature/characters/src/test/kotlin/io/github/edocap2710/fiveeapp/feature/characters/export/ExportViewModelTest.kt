package io.github.edocap2710.fiveeapp.feature.characters.export

import androidx.lifecycle.SavedStateHandle
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRejection
import io.github.edocap2710.fiveeapp.core.data.character.CharacterTransfer
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetImport
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetNotes
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetRejection
import io.github.edocap2710.fiveeapp.core.rules.CharacterLog
import io.github.edocap2710.fiveeapp.core.rules.Decision
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.feature.characters.FakeCharacterRepository
import io.github.edocap2710.fiveeapp.feature.characters.FakePortraitCodec
import io.github.edocap2710.fiveeapp.feature.characters.sheet.SheetSamples
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalCoroutinesApi::class)
class ExportViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val characters = FakeCharacterRepository()
    private val officialSheets = FakeOfficialSheets()
    private val files by lazy { FakeUserFiles(folder.root) }
    private val savedState = SavedStateHandle()

    /** A 2024 character. */
    private val sheet = SheetSamples.wizardCleric.copy(name = "Nim: \"Quick\"")

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    private fun viewModel(id: Long = 1) =
        ExportViewModel(id, officialSheets, CharacterTransfer(characters, FakePortraitCodec), files, savedState)

    @Test
    fun theBlankSheetIsAskedForOnceThenFilled() =
        runTest {
            files.documents["blank"] = "2024"
            val model = viewModel()

            model.onExportSheet(sheet)
            assertEquals(ExportState.NeedsSheet(RulesEdition.Edition2024), model.uiState.value)

            model.onSheetPicked("blank", sheet)
            val ready = ExportState.Ready(ExportKind.OfficialSheet, "Nim Quick.pdf")
            assertEquals(ready, model.uiState.value)

            model.onDismiss()
            assertEquals(ExportState.Idle, model.uiState.value)
            model.onExportSheet(sheet)
            assertEquals(ready, model.uiState.value)
        }

    @Test
    fun aWrongFileSaysWhyAndAsksAgain() =
        runTest {
            files.documents["printable"] = "no boxes"
            val model = viewModel()

            model.onSheetPicked("printable", sheet)
            assertEquals(
                ExportState.NeedsSheet(RulesEdition.Edition2024, rejection = SheetRejection.NoFields),
                model.uiState.value,
            )
            model.onSheetPicked("gone", sheet)
            assertEquals(
                ExportState.NeedsSheet(RulesEdition.Edition2024, rejection = SheetRejection.Unreadable),
                model.uiState.value,
            )
        }

    @Test
    fun theSheetOfTheOtherEditionIsKeptForIt() =
        runTest {
            files.documents["old"] = "2014"
            val model = viewModel()

            model.onSheetPicked("old", sheet)

            assertEquals(
                ExportState.NeedsSheet(RulesEdition.Edition2024, keptForOtherEdition = true),
                model.uiState.value,
            )
            assertEquals(setOf(RulesEdition.Edition2014), officialSheets.sheets.value.keys)
        }

    @Test
    fun theFilledSheetIsSavedAndSharedWithItsNotes() =
        runTest {
            officialSheets.import { "2024".byteInputStream() }
            officialSheets.notes = SheetNotes(spellsInText = 3)
            val model = viewModel()
            model.onExportSheet(sheet)

            model.onSave(FakeUserFiles.FULL)
            assertEquals(false, (model.uiState.value as ExportState.Ready).saved)
            model.onSave("place")
            val ready = model.uiState.value as ExportState.Ready
            assertEquals(true, ready.saved)
            assertEquals(3, ready.notes.spellsInText)
            assertEquals(sheet.name, files.documents["place"])

            var shared: String? = null
            model.onShare { shared = it }
            assertEquals("share:Nim Quick.pdf", shared)
        }

    @Test
    fun theFileSurvivesTheEndOfTheAppWhilePickingAPlace() =
        runTest {
            officialSheets.import { "2024".byteInputStream() }
            viewModel().onExportSheet(sheet)

            val recreated = viewModel()
            recreated.onSave("place")

            assertEquals(
                ExportState.Ready(ExportKind.OfficialSheet, "Nim Quick.pdf", saved = true),
                recreated.uiState.value,
            )
        }

    @Test
    fun aCharacterFileCanBeImportedAgain() =
        runTest {
            val log = CharacterLog(RulesEdition.Edition2024, listOf(Decision.GainClassLevel("class:fighter|xphb")))
            val id = characters.create("Grom", log, emptyMap())
            val model = viewModel(id)

            model.onExportCharacter("Grom")
            model.uiState.first { it is ExportState.Ready }
            model.onSave("place")
            assertEquals(ExportState.Ready(ExportKind.CharacterFile, "Grom.json", saved = true), model.uiState.value)

            val import = ImportViewModel(CharacterTransfer(characters, FakePortraitCodec), files)
            import.onFilePicked("place")
            val copy = checkNotNull(import.uiState.value.importedId)
            assertEquals(
                "Grom (2)",
                characters.saved.value
                    .getValue(copy)
                    .name,
            )
            assertEquals(
                log,
                characters.saved.value
                    .getValue(copy)
                    .log,
            )
            import.onDone()
            assertEquals(ImportUiState(), import.uiState.value)
        }

    @Test
    fun aMissingCharacterCannotBeExported() =
        runTest {
            val model = viewModel(7)
            model.onExportCharacter("Grom")
            assertEquals(ExportState.Failed, model.uiState.value)
        }

    @Test
    fun aRejectedImportSaysWhy() =
        runTest {
            files.documents["note"] = "a shopping list"
            val import = ImportViewModel(CharacterTransfer(characters, FakePortraitCodec), files)

            import.onFilePicked("note")
            assertEquals(CharacterRejection.NotACharacter, import.uiState.value.rejection)
            import.onFilePicked("gone")
            assertEquals(CharacterRejection.Unreadable, import.uiState.value.rejection)
            assertTrue(characters.saved.value.isEmpty())
        }

    @Test
    fun theSheetsScreenAddsAndRemovesSheets() =
        runTest {
            files.documents["old"] = "2014"
            val model = OfficialSheetsViewModel(officialSheets, files)
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { model.uiState.collect {} }

            model.onFilePicked(RulesEdition.Edition2024, "old")

            val state = model.uiState.value
            assertEquals(setOf(RulesEdition.Edition2014), state.sheets.keys)
            assertEquals(SheetImport.Imported(RulesEdition.Edition2014), state.lastImport)
            assertEquals(RulesEdition.Edition2024, state.requested)

            model.onRemove(RulesEdition.Edition2014)
            assertTrue(
                model.uiState.value.sheets
                    .isEmpty(),
            )
            assertEquals(null, model.uiState.value.lastImport)
        }
}
