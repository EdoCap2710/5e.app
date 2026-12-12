package io.github.edocap2710.fiveeapp.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.image.ImageLoading
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

/** The "Load images" row: shows the current choice and opens a dialog to change it. */
@Composable
internal fun ImageLoadingItem(
    selected: ImageLoading,
    onSelected: (ImageLoading) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dialogOpen by rememberSaveable { mutableStateOf(false) }
    ListItem(
        onClick = { dialogOpen = true },
        supportingContent = { Text(stringResource(selected.labelRes)) },
        modifier = modifier,
    ) {
        Text(stringResource(R.string.settings_images))
    }
    if (dialogOpen) {
        ImageLoadingDialog(
            selected = selected,
            onSelected = {
                dialogOpen = false
                onSelected(it)
            },
            onDismiss = { dialogOpen = false },
        )
    }
}

@Composable
private fun ImageLoadingDialog(
    selected: ImageLoading,
    onSelected: (ImageLoading) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_images)) },
        text = {
            Column(Modifier.selectableGroup()) {
                ImageLoading.entries.forEach { option ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .selectable(
                                    selected = option == selected,
                                    onClick = { onSelected(option) },
                                    role = Role.RadioButton,
                                ),
                    ) {
                        RadioButton(selected = option == selected, onClick = null)
                        Text(stringResource(option.labelRes), style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.settings_images_cancel)) }
        },
    )
}

private val ImageLoading.labelRes: Int
    get() =
        when (this) {
            ImageLoading.Always -> R.string.settings_images_always
            ImageLoading.WifiOnly -> R.string.settings_images_wifi_only
            ImageLoading.Never -> R.string.settings_images_never
        }

@PreviewLightDark
@Composable
private fun ImageLoadingDialogPreview() {
    FiveeTheme(dynamicColor = false) {
        ImageLoadingDialog(selected = ImageLoading.WifiOnly, onSelected = {}, onDismiss = {})
    }
}
