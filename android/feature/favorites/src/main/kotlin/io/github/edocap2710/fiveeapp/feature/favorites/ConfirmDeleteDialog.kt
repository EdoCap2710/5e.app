package io.github.edocap2710.fiveeapp.feature.favorites

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

/** Asks before deleting the collection called [name]; deleting it does not touch the entries in it. */
@Composable
internal fun ConfirmDeleteDialog(
    name: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        title = { Text(stringResource(R.string.favorites_delete_collection_title)) },
        text = { Text(stringResource(R.string.favorites_delete_collection_message, name)) },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(stringResource(R.string.favorites_delete), color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.favorites_cancel)) }
        },
    )
}

@PreviewLightDark
@Composable
private fun ConfirmDeleteDialogPreview() {
    FiveeTheme(dynamicColor = false) {
        ConfirmDeleteDialog(name = "My warlock", onConfirm = {}, onDismiss = {})
    }
}
