package io.github.edocap2710.fiveeapp.feature.characters.export

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.data.character.CharacterRejection
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R
import org.koin.compose.viewmodel.koinViewModel

/** The action that adds a character from a file; [onImported] gets the new character's id. */
@Composable
internal fun ImportAction(
    onImported: (Long) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ImportViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.onFilePicked(uri.toString())
        }
    val currentOnImported by rememberUpdatedState(onImported)
    LaunchedEffect(state.importedId) {
        val id = state.importedId ?: return@LaunchedEffect
        viewModel.onDone()
        currentOnImported(id)
    }
    // Mail and chat apps give a JSON file many types, so the picker offers every file.
    TextButton(onClick = { picker.launchOrTell(arrayOf("*/*"), context) }, modifier = modifier) {
        Text(stringResource(R.string.import_action))
    }
    state.rejection?.let { ImportRejectedDialog(it, viewModel::onDone) }
}

@Composable
private fun ImportRejectedDialog(
    rejection: CharacterRejection,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.import_rejected_title)) },
        text = { Text(stringResource(rejection.messageRes)) },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.export_close)) } },
    )
}

@PreviewLightDark
@Composable
private fun ImportRejectedPreview() {
    FiveeTheme(dynamicColor = false) { ImportRejectedDialog(CharacterRejection.Newer, onDismiss = {}) }
}
