package io.github.edocap2710.fiveeapp.feature.characters.export

import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.data.officialsheet.ImportedSheet
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetImport
import io.github.edocap2710.fiveeapp.core.data.officialsheet.SheetRejection
import io.github.edocap2710.fiveeapp.core.rules.RulesEdition
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R
import org.koin.compose.viewmodel.koinViewModel
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/** Stateful entry point: binds [OfficialSheetsScreen] to its [OfficialSheetsViewModel]. */
@Composable
internal fun OfficialSheetsRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: OfficialSheetsViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var requested by rememberSaveable { mutableStateOf(RulesEdition.Edition2024) }
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            if (uri != null) viewModel.onFilePicked(requested, uri.toString())
        }
    OfficialSheetsScreen(
        state = state,
        onPick = { edition ->
            requested = edition
            picker.launchOrTell(PdfMimeTypes, context)
        },
        onRemove = viewModel::onRemove,
        onBack = onBack,
        modifier = modifier,
    )
}

/** The blank official sheets in the app, one card per edition: add, replace or remove. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun OfficialSheetsScreen(
    state: OfficialSheetsUiState,
    onPick: (RulesEdition) -> Unit,
    onRemove: (RulesEdition) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.official_sheets_title)) },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.characters_back),
                    )
                }
            },
            // The app shell already pads the content for the status bar.
            windowInsets = WindowInsets(0.dp),
        )
        if (state.loading) return@Column
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                Modifier.widthIn(max = ContentMaxWidth).fillMaxWidth().padding(top = 8.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                Text(
                    stringResource(R.string.official_sheets_intro),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                RulesEdition.entries.reversed().forEach { edition ->
                    SheetCard(edition, state, onPick = { onPick(edition) }, onRemove = { onRemove(edition) })
                }
            }
        }
    }
}

private val ContentMaxWidth = 640.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SheetCard(
    edition: RulesEdition,
    state: OfficialSheetsUiState,
    onPick: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sheet = state.sheets[edition]
    Card(modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                stringResource(edition.sheetLabelRes),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                if (sheet == null) stringResource(R.string.official_sheets_missing) else sheet.summary(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (state.requested == edition) ImportOutcome(edition, state)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (sheet == null) {
                    Button(onClick = onPick, enabled = !state.importing) {
                        Text(stringResource(R.string.export_choose_file))
                    }
                    BlankSheetLink(edition)
                } else {
                    OutlinedButton(onClick = onPick, enabled = !state.importing) {
                        Text(stringResource(R.string.official_sheets_replace))
                    }
                    TextButton(onClick = onRemove, enabled = !state.importing) {
                        Text(stringResource(R.string.official_sheets_remove))
                    }
                }
            }
        }
    }
}

/** What came of the file just picked from the card of [edition]. */
@Composable
private fun ImportOutcome(
    edition: RulesEdition,
    state: OfficialSheetsUiState,
) {
    when (val result = state.lastImport) {
        null -> {
            if (state.importing) LinearProgressIndicator(Modifier.fillMaxWidth())
        }

        is SheetImport.Rejected -> {
            ImportMessage(stringResource(result.reason.messageRes), isError = true)
        }

        is SheetImport.Imported -> {
            val sheetName = stringResource(result.edition.sheetLabelRes)
            ImportMessage(
                if (result.edition == edition) {
                    stringResource(R.string.official_sheets_added)
                } else {
                    stringResource(R.string.official_sheets_added_other, sheetName)
                },
            )
        }
    }
}

/** "Added on 15 Dec 2026 · 386 kB". */
@Composable
private fun ImportedSheet.summary(): String {
    val locale = LocalConfiguration.current.locales[0]
    val date =
        DateTimeFormatter
            .ofLocalizedDate(FormatStyle.MEDIUM)
            .withLocale(locale)
            .withZone(ZoneId.systemDefault())
            .format(importedAt)
    val size = Formatter.formatShortFileSize(LocalContext.current, sizeBytes)
    return stringResource(R.string.official_sheets_summary, date, size)
}

private val previewState =
    OfficialSheetsUiState(
        loading = false,
        sheets =
            mapOf(
                RulesEdition.Edition2024 to
                    ImportedSheet(RulesEdition.Edition2024, 386_250, Instant.parse("2026-12-15T10:00:00Z")),
            ),
        lastImport = SheetImport.Rejected(SheetRejection.NoFields),
        requested = RulesEdition.Edition2014,
    )

@PreviewLightDark
@Preview(widthDp = 900, heightDp = 600)
@Composable
private fun OfficialSheetsPreview() {
    FiveeTheme(dynamicColor = false) { OfficialSheetsScreen(previewState, {}, {}, {}) }
}
