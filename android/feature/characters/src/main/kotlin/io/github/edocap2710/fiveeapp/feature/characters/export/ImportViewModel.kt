package io.github.edocap2710.fiveeapp.feature.characters.export

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.edocap2710.fiveeapp.core.data.character.CharacterImport
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRejection
import io.github.edocap2710.fiveeapp.core.data.character.CharacterTransfer
import io.github.edocap2710.fiveeapp.core.data.files.UserFiles
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ImportUiState(
    /** Why the file just picked was not imported, until the message is closed. */
    val rejection: CharacterRejection? = null,
    /** The character just imported, until its sheet is opened. */
    val importedId: Long? = null,
)

/** State holder of the import of a character from a file. */
class ImportViewModel(
    private val transfer: CharacterTransfer,
    private val files: UserFiles,
) : ViewModel() {
    private val mutableState = MutableStateFlow(ImportUiState())
    val uiState: StateFlow<ImportUiState> = mutableState.asStateFlow()

    fun onFilePicked(uri: String) {
        viewModelScope.launch {
            val text = files.readText(uri, MAX_BYTES)
            val result =
                if (text == null) CharacterImport.Rejected(CharacterRejection.Unreadable) else transfer.import(text)
            mutableState.value =
                when (result) {
                    is CharacterImport.Imported -> ImportUiState(importedId = result.id)
                    is CharacterImport.Rejected -> ImportUiState(rejection = result.reason)
                }
        }
    }

    /** The message was closed or the imported character opened. */
    fun onDone() {
        mutableState.value = ImportUiState()
    }

    private companion object {
        /** Far more than any character takes. */
        const val MAX_BYTES = 1024 * 1024
    }
}
