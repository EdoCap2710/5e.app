package io.github.edocap2710.fiveeapp.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.edocap2710.fiveeapp.core.data.prefs.AppLanguage
import io.github.edocap2710.fiveeapp.core.data.prefs.AppTheme
import io.github.edocap2710.fiveeapp.core.data.prefs.ThemeMode
import io.github.edocap2710.fiveeapp.core.data.update.DataUpdateState
import io.github.edocap2710.fiveeapp.core.data.update.InstalledData
import io.github.edocap2710.fiveeapp.core.data.update.UpdateOutcome
import io.github.edocap2710.fiveeapp.core.data.update.UpdateProgress
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.image.ImageLoading
import io.github.edocap2710.fiveeapp.core.ui.component.SearchAction
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.core.ui.theme.isDynamicColorAvailable
import org.koin.compose.viewmodel.koinViewModel
import java.time.Instant

/** Stateful entry point: binds [SettingsScreen] to its [SettingsViewModel]. */
@Composable
internal fun SettingsRoute(
    onOpenBooks: () -> Unit,
    onRestartApp: () -> Unit,
    modifier: Modifier = Modifier,
    onSearch: () -> Unit = {},
    onOpenOfficialSheets: () -> Unit = {},
    appVersion: String? = null,
    viewModel: SettingsViewModel = koinViewModel(),
    appearanceViewModel: AppearanceViewModel = koinViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val appearance by appearanceViewModel.uiState.collectAsStateWithLifecycle()
    SettingsScreen(
        state = state,
        onEditionSelected = viewModel::onEditionSelected,
        onOpenBooks = onOpenBooks,
        onSearch = onSearch,
        onOpenOfficialSheets = onOpenOfficialSheets,
        appearance = appearance,
        appearanceActions =
            AppearanceActions(
                onLanguageSelected = appearanceViewModel::onLanguageSelected,
                onThemeSelected = appearanceViewModel::onThemeSelected,
                onThemeModeSelected = appearanceViewModel::onThemeModeSelected,
                onUseDeviceColorsChanged = appearanceViewModel::onUseDeviceColorsChanged,
            ),
        onImageLoadingSelected = viewModel::onImageLoadingSelected,
        dataActions =
            DataUpdateActions(
                onCheckNow = viewModel::onCheckNow,
                onRestart = onRestartApp,
                onAutomaticChanged = viewModel::onAutomaticUpdatesChanged,
                onWifiOnlyChanged = viewModel::onWifiOnlyChanged,
            ),
        modifier = modifier,
        appVersion = appVersion,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
    state: SettingsUiState,
    onEditionSelected: (Edition) -> Unit,
    modifier: Modifier = Modifier,
    onOpenBooks: () -> Unit = {},
    onSearch: () -> Unit = {},
    onOpenOfficialSheets: () -> Unit = {},
    appearance: AppearanceUiState = AppearanceUiState(),
    appearanceActions: AppearanceActions = AppearanceActions(),
    onImageLoadingSelected: (ImageLoading) -> Unit = {},
    dataActions: DataUpdateActions = DataUpdateActions(),
    appVersion: String? = null,
) {
    Column(modifier = modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(stringResource(R.string.settings_title)) },
            actions = { SearchAction(onClick = onSearch) },
            // The app shell already pads the content for the status bar.
            windowInsets = WindowInsets(0.dp),
        )
        SettingsContent(
            state = state,
            onEditionSelected = onEditionSelected,
            onOpenBooks = onOpenBooks,
            onOpenOfficialSheets = onOpenOfficialSheets,
            appearance = appearance,
            appearanceActions = appearanceActions,
            onImageLoadingSelected = onImageLoadingSelected,
            dataActions = dataActions,
            appVersion = appVersion,
        )
    }
}

/**
 * The sections, one column of list rows. Rows keep the list item's own 16dp inset; other controls (chips,
 * theme grid) are padded to line up with them. On a wide window the column keeps a readable width.
 */
@Composable
private fun SettingsContent(
    state: SettingsUiState,
    onEditionSelected: (Edition) -> Unit,
    onOpenBooks: () -> Unit,
    onOpenOfficialSheets: () -> Unit,
    appearance: AppearanceUiState,
    appearanceActions: AppearanceActions,
    onImageLoadingSelected: (ImageLoading) -> Unit,
    dataActions: DataUpdateActions,
    appVersion: String?,
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = SettingsMaxWidth).fillMaxWidth()) {
            SectionHeader(stringResource(R.string.settings_section_content))
            SettingLabel(stringResource(R.string.settings_edition))
            EditionChips(
                selected = state.edition,
                onEditionSelected = onEditionSelected,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            BooksItem(state = state, onClick = onOpenBooks)
            ImageLoadingItem(selected = state.imageLoading, onSelected = onImageLoadingSelected)
            OfficialSheetsItem(onClick = onOpenOfficialSheets)

            SectionHeader(stringResource(R.string.settings_appearance))
            AppearanceSection(
                state = appearance,
                deviceColorsAvailable = isDynamicColorAvailable,
                actions = appearanceActions,
            )

            SectionHeader(stringResource(R.string.settings_data))
            DataUpdateSection(
                data = state.data,
                status = state.dataStatus,
                onCheckNow = dataActions.onCheckNow,
                onRestart = dataActions.onRestart,
                onAutomaticChanged = dataActions.onAutomaticChanged,
                onWifiOnlyChanged = dataActions.onWifiOnlyChanged,
            )

            SectionHeader(stringResource(R.string.settings_about))
            AboutSection(appVersion = appVersion, data = state.data)
        }
    }
}

/** Widest column of settings on a large window: rows wider than this are hard to scan. */
internal val SettingsMaxWidth = 640.dp

/** The title of a group of settings, in the accent colour, with room above it to separate the groups. */
@Composable
internal fun SectionHeader(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 24.dp, bottom = 8.dp).semantics { heading() },
    )
}

/** A small label above a control that is not a list row (chips, the theme grid, a segmented button). */
@Composable
internal fun SettingLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
    )
}

@Composable
internal fun EditionChips(
    selected: Edition,
    onEditionSelected: (Edition) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Edition.entries.forEach { edition ->
            FilterChip(
                selected = selected == edition,
                onClick = { onEditionSelected(edition) },
                label = { Text(stringResource(edition.labelRes)) },
                leadingIcon =
                    if (selected == edition) {
                        {
                            Icon(
                                Icons.Filled.Check,
                                contentDescription = null,
                                modifier = Modifier.size(FilterChipDefaults.IconSize),
                            )
                        }
                    } else {
                        null
                    },
            )
        }
    }
}

/** Events of the appearance section, bundled to keep [SettingsScreen]'s signature short. */
internal data class AppearanceActions(
    val onLanguageSelected: (AppLanguage) -> Unit = {},
    val onThemeSelected: (AppTheme) -> Unit = {},
    val onThemeModeSelected: (ThemeMode) -> Unit = {},
    val onUseDeviceColorsChanged: (Boolean) -> Unit = {},
)

/** Events of the data section, bundled to keep [SettingsScreen]'s signature short. */
internal data class DataUpdateActions(
    val onCheckNow: () -> Unit = {},
    val onRestart: () -> Unit = {},
    val onAutomaticChanged: (Boolean) -> Unit = {},
    val onWifiOnlyChanged: (Boolean) -> Unit = {},
)

@Composable
private fun BooksItem(
    state: SettingsUiState,
    onClick: () -> Unit,
) {
    val enabled = state.enabledBooks
    val total = state.totalBooks
    ListItem(
        onClick = onClick,
        supportingContent =
            if (enabled != null && total != null) {
                {
                    Text(
                        if (enabled == total) {
                            stringResource(R.string.settings_books_summary_all)
                        } else {
                            pluralStringResource(R.plurals.settings_books_summary, total, enabled, total)
                        },
                    )
                }
            } else {
                null
            },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
    ) {
        Text(stringResource(R.string.settings_books))
    }
}

/** Opens the blank sheets that characters are exported on. */
@Composable
private fun OfficialSheetsItem(onClick: () -> Unit) {
    ListItem(
        onClick = onClick,
        supportingContent = { Text(stringResource(R.string.settings_official_sheets_summary)) },
        trailingContent = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null) },
    ) {
        Text(stringResource(R.string.settings_official_sheets))
    }
}

private val Edition.labelRes: Int
    get() =
        when (this) {
            Edition.Classic -> R.string.settings_edition_2014
            Edition.Modern -> R.string.settings_edition_2024
        }

@PreviewLightDark
@Composable
private fun SettingsScreenPreview() {
    FiveeTheme(dynamicColor = false) {
        SettingsScreen(
            state = SettingsUiState(edition = Edition.Modern, totalBooks = 140, enabledBooks = 3, data = sampleData),
            onEditionSelected = {},
            appVersion = "1.0",
        )
    }
}

@PreviewLightDark
@Composable
private fun SettingsScreenUpdateReadyPreview() {
    FiveeTheme(dynamicColor = false) {
        SettingsScreen(
            state =
                SettingsUiState(
                    totalBooks = 140,
                    enabledBooks = 140,
                    data = sampleData.copy(pendingDataVersion = "v2.43.0+20261218120000"),
                ),
            onEditionSelected = {},
        )
    }
}

@Preview(widthDp = 900, heightDp = 700)
@Composable
private fun SettingsScreenDownloadingWidePreview() {
    FiveeTheme(dynamicColor = false) {
        SettingsScreen(
            appVersion = "1.0",
            state =
                SettingsUiState(
                    data =
                        sampleData.copy(
                            progress = UpdateProgress.Downloading(bytesRead = 6_000_000, totalBytes = 19_000_000),
                        ),
                ),
            onEditionSelected = {},
        )
    }
}

private val sampleData =
    DataUpdateState(
        installed =
            InstalledData(
                dataVersion = "v2.42.0+20261211120000",
                upstreamTag = "v2.42.0",
                builtAt = Instant.parse("2026-12-11T12:00:00Z"),
            ),
        lastCheckAt = Instant.parse("2026-12-12T08:30:00Z"),
        lastOutcome = UpdateOutcome.UpToDate,
    )
