package io.github.edocap2710.fiveeapp.feature.characters.export

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.character.CharacterTransfer
import io.github.edocap2710.fiveeapp.core.data.files.UserFiles
import io.github.edocap2710.fiveeapp.core.data.officialsheet.OfficialSheetRepository
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetFilling
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetImport
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetNotes
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetRejection
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

/** What a character can be exported as. */
enum class ExportKind(
    val mimeType: String,
    val extension: String,
) {
    /** The official character sheet, filled. */
    OfficialSheet("application/pdf", "pdf"),

    /** The character as data, for this app on another device. */
    CharacterFile("application/json", "json"),
}

/** Where the export of a character stands; everything but [Idle] is a dialog. */
sealed interface ExportState {
    data object Idle : ExportState

    /** The blank sheet of [edition] has to be picked first. */
    data class NeedsSheet(
        val edition: RulesEdition,
        /** Why the file just picked did not do. */
        val rejection: SheetRejection? = null,
        /** True if the file just picked was the sheet of the other edition, and was kept for it. */
        val keptForOtherEdition: Boolean = false,
    ) : ExportState

    data object Working : ExportState

    /** The file is made and waits to be saved or shared. */
    data class Ready(
        val kind: ExportKind,
        val fileName: String,
        val notes: SheetNotes = SheetNotes(),
        /** Whether the last attempt to save it went well; null before the first. */
        val saved: Boolean? = null,
    ) : ExportState

    data object Failed : ExportState
}

/**
 * State holder of the export of one character: as the official sheet of its edition, once the user has given the app
 * the blank one, or as a file for another device. The file is made first, then saved or shared from the dialog.
 */
class ExportViewModel(
    private val characterId: Long,
    private val officialSheets: OfficialSheetRepository,
    private val transfer: CharacterTransfer,
    private val files: UserFiles,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    private val mutableState = MutableStateFlow(restored())
    val uiState: StateFlow<ExportState> = mutableState.asStateFlow()

    /** The system may end the app while its file picker is open: the made file and its dialog come back. */
    private fun restored(): ExportState {
        val name = savedState.get<String>(FILE_NAME) ?: return ExportState.Idle
        val kind = ExportKind.entries.firstOrNull { name.endsWith(".${it.extension}") } ?: return ExportState.Idle
        return ExportState.Ready(kind, name)
    }

    private fun show(state: ExportState) {
        savedState[FILE_NAME] = (state as? ExportState.Ready)?.fileName
        mutableState.value = state
    }

    fun onExportSheet(sheet: CharacterSheetModel) {
        show(ExportState.Working)
        viewModelScope.launch { fill(sheet) }
    }

    private suspend fun fill(sheet: CharacterSheetModel) {
        val name = UserFiles.nameFor(sheet.name, ExportKind.OfficialSheet.extension)
        show(
            when (val filling = officialSheets.fill(sheet, files.create(name))) {
                is SheetFilling.Filled -> ExportState.Ready(ExportKind.OfficialSheet, name, filling.notes)
                SheetFilling.NoBlankSheet -> ExportState.NeedsSheet(sheet.edition)
                SheetFilling.Failed -> ExportState.Failed
            },
        )
    }

    /** The user picked the blank sheet [uri] for the character [sheet]. */
    fun onSheetPicked(
        uri: String,
        sheet: CharacterSheetModel,
    ) {
        show(ExportState.Working)
        viewModelScope.launch {
            when (val result = officialSheets.import { files.open(uri) }) {
                is SheetImport.Rejected -> {
                    show(ExportState.NeedsSheet(sheet.edition, rejection = result.reason))
                }

                is SheetImport.Imported -> {
                    if (result.edition == sheet.edition) {
                        fill(sheet)
                    } else {
                        show(ExportState.NeedsSheet(sheet.edition, keptForOtherEdition = true))
                    }
                }
            }
        }
    }

    fun onExportCharacter(name: String) {
        viewModelScope.launch {
            val text = transfer.export(characterId)
            val fileName = UserFiles.nameFor(name, ExportKind.CharacterFile.extension)
            val made =
                text != null &&
                    withContext(Dispatchers.IO) {
                        try {
                            files.create(fileName).writeText(text)
                            true
                        } catch (_: IOException) {
                            false
                        }
                    }
            show(if (made) ExportState.Ready(ExportKind.CharacterFile, fileName) else ExportState.Failed)
        }
    }

    /** The user picked the place [uri] for the file. */
    fun onSave(uri: String) {
        val ready = mutableState.value as? ExportState.Ready ?: return
        viewModelScope.launch {
            val file = files.find(ready.fileName)
            val saved = file != null && files.save(file, uri)
            mutableState.update { if (it is ExportState.Ready) it.copy(saved = saved) else it }
        }
    }

    /** Hands [share] the address of the file for another app. */
    fun onShare(share: (String) -> Unit) {
        val ready = mutableState.value as? ExportState.Ready ?: return
        viewModelScope.launch {
            val file = files.find(ready.fileName)
            if (file == null) show(ExportState.Failed) else share(files.shareUri(file))
        }
    }

    fun onDismiss() = show(ExportState.Idle)

    private companion object {
        const val FILE_NAME = "exportedFile"
    }
}
