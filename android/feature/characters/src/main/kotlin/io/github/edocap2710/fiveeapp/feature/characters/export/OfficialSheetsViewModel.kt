package io.github.edocap2710.fiveeapp.feature.characters.export

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.files.UserFiles
import io.github.edocap2710.fiveeapp.core.data.officialsheet.ImportedSheet
import io.github.edocap2710.fiveeapp.core.data.officialsheet.OfficialSheetRepository
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetImport
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class OfficialSheetsUiState(
    val loading: Boolean = true,
    val sheets: Map<RulesEdition, ImportedSheet> = emptyMap(),
    /** True while a picked file is being read. */
    val importing: Boolean = false,
    /** Outcome of the last import, until the next one. */
    val lastImport: SheetImport? = null,
    /** The edition whose "add" or "replace" led to [lastImport]. */
    val requested: RulesEdition? = null,
)

/** State holder of the screen that lists, replaces and removes the imported blank sheets. */
class OfficialSheetsViewModel(
    private val repository: OfficialSheetRepository,
    private val files: UserFiles,
) : ViewModel() {
    private data class Import(
        val running: Boolean = false,
        val result: SheetImport? = null,
        val requested: RulesEdition? = null,
    )

    private val import = MutableStateFlow(Import())

    val uiState: StateFlow<OfficialSheetsUiState> =
        combine(repository.sheets, import) { sheets, import ->
            OfficialSheetsUiState(
                loading = false,
                sheets = sheets,
                importing = import.running,
                lastImport = import.result,
                requested = import.requested,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), OfficialSheetsUiState())

    /** A file was picked for the sheet of [edition]; the app goes by what the file is. */
    fun onFilePicked(
        edition: RulesEdition,
        uri: String,
    ) {
        import.value = Import(running = true, requested = edition)
        viewModelScope.launch {
            val result = repository.import { files.open(uri) }
            import.update { it.copy(running = false, result = result) }
        }
    }

    fun onRemove(edition: RulesEdition) {
        import.value = Import()
        viewModelScope.launch { repository.remove(edition) }
    }

    private companion object {
        const val STOP_TIMEOUT_MS = 5_000L
    }
}
