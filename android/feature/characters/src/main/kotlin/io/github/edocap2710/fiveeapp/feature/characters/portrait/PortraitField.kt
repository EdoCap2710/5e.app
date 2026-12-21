package io.github.edocap2710.fiveeapp.feature.characters.portrait

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.data.character.Portrait
import io.github.edocap2710.fiveeapp.core.data.character.PortraitCrop
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R
import io.github.edocap2710.fiveeapp.feature.characters.export.launchOrTell

/** What the portrait in a form can ask for. */
internal data class PortraitActions(
    val onPicked: (String) -> Unit = {},
    val onCrop: (PortraitCrop) -> Unit = {},
    val onCropCancelled: () -> Unit = {},
    val onPictureRejected: () -> Unit = {},
    val onRejectionSeen: () -> Unit = {},
    val onRemove: () -> Unit = {},
)

/**
 * The portrait in a form, with what picks it from the system's photo picker, replaces or removes it. While a [picture]
 * just picked is being cropped, its dialog.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PortraitField(
    portrait: Portrait?,
    name: String,
    picture: String?,
    rejected: Boolean,
    actions: PortraitActions,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val picker =
        rememberLauncherForActivityResult(PickVisualMedia()) { uri -> uri?.let { actions.onPicked(it.toString()) } }
    val pick = { picker.launchOrTell(PickVisualMediaRequest(PickVisualMedia.ImageOnly), context) }
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CharacterPortrait(
            picture = portrait?.let(PortraitPicture::Draft),
            name = name,
            size = 96.dp,
            shape = MaterialTheme.shapes.large,
            description = stringResource(R.string.portrait_title),
        )
        if (portrait == null) {
            OutlinedButton(onClick = pick) { Text(stringResource(R.string.portrait_add)) }
        } else {
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = pick) { Text(stringResource(R.string.portrait_replace)) }
                TextButton(onClick = actions.onRemove) { Text(stringResource(R.string.portrait_remove)) }
            }
        }
    }
    if (picture != null) {
        CropDialog(picture, actions.onCrop, actions.onCropCancelled, actions.onPictureRejected)
    }
    if (rejected) {
        AlertDialog(
            onDismissRequest = actions.onRejectionSeen,
            text = { Text(stringResource(R.string.portrait_unreadable)) },
            confirmButton = {
                TextButton(onClick = actions.onRejectionSeen) { Text(stringResource(R.string.export_close)) }
            },
        )
    }
}

@PreviewLightDark
@Composable
private fun PortraitFieldPreview() {
    FiveeTheme(dynamicColor = false) {
        PortraitField(null, "Nim", picture = null, rejected = false, actions = PortraitActions())
    }
}
