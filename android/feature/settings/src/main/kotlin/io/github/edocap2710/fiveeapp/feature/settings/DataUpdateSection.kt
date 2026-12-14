package io.github.edocap2710.fiveeapp.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.update.DataUpdateState
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/**
 * The "Rules data" section: what the updater knows (status, last check, progress) with its actions, then the
 * update settings. The version details are in the about section, out of the way.
 */
@Composable
internal fun DataUpdateSection(
    data: DataUpdateState,
    status: DataUpdateStatus,
    onCheckNow: () -> Unit,
    onRestart: () -> Unit,
    onAutomaticChanged: (Boolean) -> Unit,
    onWifiOnlyChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val formatter = rememberDateTimeFormatter()
    Column(modifier = modifier) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = status.text() ?: stringResource(R.string.settings_data_never_checked),
                style = MaterialTheme.typography.bodyLarge,
            )
            data.lastCheckAt?.let { lastCheck ->
                Text(
                    text = stringResource(R.string.settings_data_last_checked, formatter.format(lastCheck)),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            StatusProgress(status = status, modifier = Modifier.padding(top = 8.dp))
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (status is DataUpdateStatus.ReadyToApply) {
                    Button(onClick = onRestart) { Text(stringResource(R.string.settings_data_restart)) }
                }
                OutlinedButton(onClick = onCheckNow, enabled = !status.isBusy) {
                    Text(stringResource(R.string.settings_data_check_now))
                }
            }
        }
        SwitchRow(
            title = stringResource(R.string.settings_data_automatic),
            summary = stringResource(R.string.settings_data_automatic_summary),
            checked = data.settings.automatic,
            onCheckedChange = onAutomaticChanged,
        )
        SwitchRow(
            title = stringResource(R.string.settings_data_wifi_only),
            summary = stringResource(R.string.settings_data_wifi_only_summary),
            checked = data.settings.wifiOnly,
            enabled = data.settings.automatic,
            onCheckedChange = onWifiOnlyChanged,
        )
    }
}

/** The "About" section: the app version and the installed rules data, as label and value pairs. */
@Composable
internal fun AboutSection(
    appVersion: String?,
    data: DataUpdateState,
    modifier: Modifier = Modifier,
) {
    val formatter = rememberDateTimeFormatter()
    val installed = data.installed
    val unknown = stringResource(R.string.settings_data_unknown)
    Column(modifier = modifier.padding(horizontal = 16.dp)) {
        if (appVersion != null) InfoRow(stringResource(R.string.settings_about_app_version), appVersion)
        InfoRow(
            label = stringResource(R.string.settings_data_version),
            value = installed?.dataVersion ?: stringResource(R.string.settings_data_not_installed),
        )
        if (installed != null) {
            InfoRow(stringResource(R.string.settings_data_upstream), installed.upstreamTag ?: unknown)
            InfoRow(stringResource(R.string.settings_data_built), installed.builtAt?.let(formatter::format) ?: unknown)
        }
    }
}

/** One fact: the [label] on the start side, the [value] on the end side, wrapping under it when long. */
@Composable
private fun InfoRow(
    label: String,
    value: String,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .heightIn(
                    min = 40.dp,
                ).padding(vertical = 8.dp)
                .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun StatusProgress(
    status: DataUpdateStatus,
    modifier: Modifier = Modifier,
) {
    when (status) {
        is DataUpdateStatus.Downloading -> {
            LinearProgressIndicator(progress = { status.percent / 100f }, modifier = modifier.fillMaxWidth())
        }

        DataUpdateStatus.Checking, DataUpdateStatus.Verifying -> {
            LinearProgressIndicator(modifier = modifier.fillMaxWidth())
        }

        else -> {}
    }
}

@Composable
private fun DataUpdateStatus.text(): String? =
    when (this) {
        DataUpdateStatus.Checking -> stringResource(R.string.settings_data_status_checking)
        is DataUpdateStatus.Downloading -> stringResource(R.string.settings_data_status_downloading, percent)
        DataUpdateStatus.Verifying -> stringResource(R.string.settings_data_status_verifying)
        DataUpdateStatus.WaitingForNetwork -> stringResource(R.string.settings_data_status_waiting)
        is DataUpdateStatus.ReadyToApply -> stringResource(R.string.settings_data_status_ready, dataVersion)
        DataUpdateStatus.UpToDate -> stringResource(R.string.settings_data_status_up_to_date)
        DataUpdateStatus.AppUpdateRequired -> stringResource(R.string.settings_data_status_app_update)
        DataUpdateStatus.FailedNetwork -> stringResource(R.string.settings_data_status_failed_network)
        DataUpdateStatus.FailedStorage -> stringResource(R.string.settings_data_status_failed_storage)
        DataUpdateStatus.FailedResponse -> stringResource(R.string.settings_data_status_failed_response)
        DataUpdateStatus.FailedVerification -> stringResource(R.string.settings_data_status_failed_verification)
        DataUpdateStatus.None -> null
    }

/** A settings row with a title, a summary and a switch; the whole row toggles it. */
@Composable
internal fun SwitchRow(
    title: String,
    summary: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    ListItem(
        modifier =
            modifier.toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            ),
        supportingContent = { Text(summary) },
        trailingContent = { Switch(checked = checked, onCheckedChange = null, enabled = enabled) },
    ) {
        Text(title)
    }
}

/** Medium date and time in the user's locale and time zone. */
@Composable
private fun rememberDateTimeFormatter(): DateTimeFormatter {
    val locale: Locale = LocalConfiguration.current.locales[0]
    return remember(locale) {
        DateTimeFormatter
            .ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
            .withLocale(locale)
            .withZone(ZoneId.systemDefault())
    }
}
