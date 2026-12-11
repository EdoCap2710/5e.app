package io.github.edocap2710.fiveeapp.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.prefs.AppearancePreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.ThemeMode
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

/**
 * The "Appearance" section: light/dark/system theme and the "Use device colors" switch, which is
 * disabled (with a reason) where dynamic colour is not available.
 */
@Composable
internal fun AppearanceSection(
    appearance: AppearancePreferences,
    deviceColorsAvailable: Boolean,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onUseDeviceColorsChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.settings_appearance),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            text = stringResource(R.string.settings_theme),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = appearance.themeMode == mode,
                    onClick = { onThemeModeSelected(mode) },
                    shape = SegmentedButtonDefaults.itemShape(index = index, count = ThemeMode.entries.size),
                    label = { Text(stringResource(mode.labelRes)) },
                )
            }
        }
        SwitchRow(
            title = stringResource(R.string.settings_device_colors),
            summary =
                stringResource(
                    if (deviceColorsAvailable) {
                        R.string.settings_device_colors_summary
                    } else {
                        R.string.settings_device_colors_unavailable
                    },
                ),
            checked = appearance.useDeviceColors && deviceColorsAvailable,
            enabled = deviceColorsAvailable,
            onCheckedChange = onUseDeviceColorsChanged,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

private val ThemeMode.labelRes: Int
    get() =
        when (this) {
            ThemeMode.System -> R.string.settings_theme_system
            ThemeMode.Light -> R.string.settings_theme_light
            ThemeMode.Dark -> R.string.settings_theme_dark
        }

@PreviewLightDark
@Composable
private fun AppearanceSectionPreview() {
    FiveeTheme {
        AppearanceSection(
            appearance = AppearancePreferences(themeMode = ThemeMode.Dark),
            deviceColorsAvailable = true,
            onThemeModeSelected = {},
            onUseDeviceColorsChanged = {},
        )
    }
}

@PreviewLightDark
@Composable
private fun AppearanceSectionUnavailablePreview() {
    FiveeTheme {
        AppearanceSection(
            appearance = AppearancePreferences(),
            deviceColorsAvailable = false,
            onThemeModeSelected = {},
            onUseDeviceColorsChanged = {},
        )
    }
}
