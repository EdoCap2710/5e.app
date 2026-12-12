package io.github.edocap2710.fiveeapp.feature.settings

import androidx.compose.foundation.isSystemInDarkTheme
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
import io.github.edocap2710.fiveeapp.core.data.prefs.AppTheme
import io.github.edocap2710.fiveeapp.core.data.prefs.AppearancePreferences
import io.github.edocap2710.fiveeapp.core.data.prefs.ThemeMode
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

/**
 * The "Appearance" section: the theme picker (previewed in the current light or dark mode), the
 * light/dark/system mode that applies to every theme, and the "Use device colors" switch, which is
 * disabled (with a reason) where dynamic colour is not available.
 */
@Composable
internal fun AppearanceSection(
    appearance: AppearancePreferences,
    deviceColorsAvailable: Boolean,
    actions: AppearanceActions,
    modifier: Modifier = Modifier,
) {
    val deviceColors = appearance.useDeviceColors && deviceColorsAvailable
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = stringResource(R.string.settings_appearance),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() },
        )
        SectionLabel(stringResource(R.string.settings_theme))
        ThemePicker(
            selected = appearance.theme,
            darkTheme = appearance.themeMode.isDark(systemDark = isSystemInDarkTheme()),
            onThemeSelected = actions.onThemeSelected,
        )
        if (deviceColors) {
            Text(
                text = stringResource(R.string.settings_theme_device_colors_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        SectionLabel(stringResource(R.string.settings_theme_mode), Modifier.padding(top = 8.dp))
        SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
            ThemeMode.entries.forEachIndexed { index, mode ->
                SegmentedButton(
                    selected = appearance.themeMode == mode,
                    onClick = { actions.onThemeModeSelected(mode) },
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
            checked = deviceColors,
            enabled = deviceColorsAvailable,
            onCheckedChange = actions.onUseDeviceColorsChanged,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier,
) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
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
            appearance = AppearancePreferences(themeMode = ThemeMode.System, theme = AppTheme.Hoard),
            deviceColorsAvailable = true,
            actions = AppearanceActions(),
        )
    }
}

@PreviewLightDark
@Composable
private fun AppearanceSectionUnavailablePreview() {
    FiveeTheme {
        AppearanceSection(
            appearance = AppearancePreferences(useDeviceColors = true),
            deviceColorsAvailable = false,
            actions = AppearanceActions(),
        )
    }
}
