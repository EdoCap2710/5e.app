package io.github.edocap2710.fiveeapp.feature.characters.export

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetNotes
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetRejection
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetSection
import io.github.edocap2710.fiveeapp.core.data.sheet.CharacterSheetModel
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R
import org.koin.compose.viewmodel.koinViewModel
import org.koin.core.parameter.parametersOf

/** The export action of the character [sheet]: its button, the choice of what to make and the dialogs that follow. */
@Composable
internal fun ExportAction(
    characterId: Long,
    sheet: CharacterSheetModel,
    modifier: Modifier = Modifier,
    viewModel: ExportViewModel = koinViewModel(key = "export-$characterId") { parametersOf(characterId) },
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val sheetPicker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.onSheetPicked(uri.toString(), sheet)
        }
    val onSave = { uri: Uri? -> if (uri != null) viewModel.onSave(uri.toString()) }
    // One launcher per type: the type is part of the contract, which has to be the same after the app is recreated.
    val savers =
        ExportKind.entries.associateWith {
            rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(it.mimeType), onSave)
        }
    ExportMenu(
        onExportSheet = { viewModel.onExportSheet(sheet) },
        onExportCharacter = { viewModel.onExportCharacter(sheet.name) },
        modifier = modifier,
    )
    ExportDialog(
        state = state,
        onPickSheet = { sheetPicker.launchOrTell(PdfMimeTypes, context) },
        onSave = { savers.getValue(it.kind).launchOrTell(it.fileName, context) },
        onShare = { ready -> viewModel.onShare { uri -> context.share(uri, ready) } },
        onDismiss = viewModel::onDismiss,
    )
}

/** Some file providers do not know a PDF by its name and call it plain data. */
internal val PdfMimeTypes = arrayOf("application/pdf", "application/octet-stream")

/** Opens the system file picker; a few devices have none. */
internal fun <I> ManagedActivityResultLauncher<I, *>.launchOrTell(
    input: I,
    context: Context,
) {
    try {
        launch(input)
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.export_no_picker, Toast.LENGTH_LONG).show()
    }
}

private fun Context.share(
    uri: String,
    file: ExportState.Ready,
) {
    val address = uri.toUri()
    val send =
        Intent(Intent.ACTION_SEND)
            .setType(file.kind.mimeType)
            .putExtra(Intent.EXTRA_STREAM, address)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The system sheet reads the file too, for its preview: the clip carries the permission to it.
    send.clipData = ClipData.newRawUri(file.fileName, address)
    startActivity(Intent.createChooser(send, null))
}

@Composable
private fun ExportMenu(
    onExportSheet: () -> Unit,
    onExportCharacter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Filled.Share, contentDescription = stringResource(R.string.export_action))
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.export_official_sheet)) },
                onClick = {
                    expanded = false
                    onExportSheet()
                },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.export_character_file)) },
                onClick = {
                    expanded = false
                    onExportCharacter()
                },
            )
        }
    }
}

@Composable
private fun ExportDialog(
    state: ExportState,
    onPickSheet: () -> Unit,
    onSave: (ExportState.Ready) -> Unit,
    onShare: (ExportState.Ready) -> Unit,
    onDismiss: () -> Unit,
) {
    when (state) {
        ExportState.Idle -> {}

        ExportState.Working -> {
            WorkingDialog()
        }

        is ExportState.NeedsSheet -> {
            NeedsSheetDialog(state, onPickSheet, onDismiss)
        }

        is ExportState.Ready -> {
            ReadyDialog(state, onSave = { onSave(state) }, onShare = { onShare(state) }, onDismiss = onDismiss)
        }

        ExportState.Failed -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                title = { Text(stringResource(R.string.export_failed_title)) },
                text = { Text(stringResource(R.string.export_failed)) },
                confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.export_close)) } },
            )
        }
    }
}

/** Filling takes a few seconds on a slow phone; it cannot be stopped halfway, so the dialog stays. */
@Composable
private fun WorkingDialog() {
    AlertDialog(
        onDismissRequest = {},
        confirmButton = {},
        text = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator()
                Text(stringResource(R.string.export_working), style = MaterialTheme.typography.bodyLarge)
            }
        },
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    )
}

/** Asks for the blank sheet: why the app needs it, where it is published, and what was wrong with the last file. */
@Composable
private fun NeedsSheetDialog(
    state: ExportState.NeedsSheet,
    onPickSheet: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetName = stringResource(state.edition.sheetLabelRes)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.export_needs_sheet_title)) },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                state.rejection?.let { ImportMessage(stringResource(it.messageRes), isError = true) }
                if (state.keptForOtherEdition) {
                    val other = stringResource(state.edition.other.sheetLabelRes)
                    ImportMessage(stringResource(R.string.export_other_edition, other, sheetName))
                }
                // Once a file was picked, the reason for asking is known: only what to do next matters.
                if (state.rejection == null && !state.keptForOtherEdition) {
                    Text(stringResource(R.string.export_needs_sheet, sheetName))
                }
                Text(stringResource(R.string.export_needs_sheet_steps))
                BlankSheetLink(state.edition)
            }
        },
        confirmButton = { TextButton(onClick = onPickSheet) { Text(stringResource(R.string.export_choose_file)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.characters_cancel)) } },
    )
}

internal val RulesEdition.other: RulesEdition get() = RulesEdition.entries.first { it != this }

/** The outcome of an import, read aloud when it appears. */
@Composable
internal fun ImportMessage(
    text: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
) {
    Text(
        text,
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = MaterialTheme.typography.bodyLarge,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
    )
}

/** Opens the page of the official blank sheet of [edition] in the browser. */
@Composable
internal fun BlankSheetLink(
    edition: RulesEdition,
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current
    OutlinedButton(
        onClick = {
            try {
                uriHandler.openUri(edition.blankSheetUrl)
            } catch (_: IllegalArgumentException) {
                // No browser: at least say where the sheet is.
                Toast.makeText(context, edition.blankSheetUrl, Toast.LENGTH_LONG).show()
            }
        },
        modifier = modifier,
    ) {
        Text(stringResource(R.string.export_get_sheet))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReadyDialog(
    state: ExportState.Ready,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    when (state.kind) {
                        ExportKind.OfficialSheet -> R.string.export_sheet_ready
                        ExportKind.CharacterFile -> R.string.export_character_ready
                    },
                ),
            )
        },
        text = {
            Column(
                Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (state.saved) {
                    true -> {
                        ImportMessage(stringResource(R.string.export_saved))
                    }

                    false -> {
                        ImportMessage(stringResource(R.string.export_save_failed), isError = true)
                    }

                    null -> {}
                }
                state.notes.lines().forEach { Text(it) }
                Text(
                    stringResource(
                        when (state.kind) {
                            ExportKind.OfficialSheet -> R.string.export_sheet_hint
                            ExportKind.CharacterFile -> R.string.export_character_hint
                        },
                    ),
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(onClick = onSave) { Text(stringResource(R.string.characters_save)) }
                    OutlinedButton(onClick = onShare) { Text(stringResource(R.string.export_share)) }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.export_close)) } },
    )
}

@Composable
private fun PreviewDialog(state: ExportState) {
    FiveeTheme(dynamicColor = false) { ExportDialog(state, {}, {}, {}, {}) }
}

@PreviewLightDark
@Composable
private fun NeedsSheetPreview() =
    PreviewDialog(ExportState.NeedsSheet(RulesEdition.Edition2024, rejection = SheetRejection.NoFields))

@PreviewLightDark
@Composable
private fun SheetReadyPreview() =
    PreviewDialog(
        ExportState.Ready(
            ExportKind.OfficialSheet,
            "Elminster.pdf",
            SheetNotes(spellsInText = 12, cut = setOf(SheetSection.Equipment)),
        ),
    )

@PreviewLightDark
@Composable
private fun WorkingPreview() = PreviewDialog(ExportState.Working)
