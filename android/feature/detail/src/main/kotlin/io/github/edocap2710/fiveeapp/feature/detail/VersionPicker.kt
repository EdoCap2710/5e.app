package io.github.edocap2710.fiveeapp.feature.detail

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.Edition
import io.github.edocap2710.fiveeapp.core.model.EntryId
import io.github.edocap2710.fiveeapp.core.model.EntryVersion
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

/**
 * The versions of a merged entry as chips (`XPHB · 2024`, `PHB · 2014`): the shown one is selected,
 * tapping another shows it in place. The edition is named only when the versions do not all share it.
 */
@Composable
internal fun VersionPicker(
    versions: List<EntryVersion>,
    shownId: EntryId,
    onSelect: (EntryId) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mixedEditions = versions.map { it.edition }.distinct().size > 1
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.detail_versions),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        versions.forEach { version ->
            FilterChip(
                selected = version.id == shownId,
                onClick = { if (version.id != shownId) onSelect(version.id) },
                label = { Text(versionLabel(version, mixedEditions)) },
            )
        }
    }
}

/** `XPHB · 2024` when [withEdition], else just the source. */
@Composable
internal fun versionLabel(
    version: EntryVersion,
    withEdition: Boolean,
): String =
    if (withEdition) {
        stringResource(R.string.detail_version_label, version.source, version.edition.id)
    } else {
        version.source
    }

@PreviewLightDark
@Composable
private fun VersionPickerPreview() {
    FiveeTheme(dynamicColor = false) {
        VersionPicker(
            versions =
                listOf(
                    EntryVersion(EntryId("class:paladin|xphb"), "XPHB", Edition.Modern),
                    EntryVersion(EntryId("class:paladin|wow"), "WoW", Edition.Modern),
                    EntryVersion(EntryId("class:paladin|phb"), "PHB", Edition.Classic),
                ),
            shownId = EntryId("class:paladin|xphb"),
            onSelect = {},
        )
    }
}
