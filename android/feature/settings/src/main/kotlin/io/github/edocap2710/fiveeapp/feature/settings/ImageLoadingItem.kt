package io.github.edocap2710.fiveeapp.feature.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.tooling.preview.PreviewLightDark
import io.github.edocap2710.fiveeapp.core.model.image.ImageLoading
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme

/** The "Load images" row: shows the current choice and opens a dialog to change it. */
@Composable
internal fun ImageLoadingItem(
    selected: ImageLoading,
    onSelected: (ImageLoading) -> Unit,
    modifier: Modifier = Modifier,
) {
    ChoiceItem(
        title = stringResource(R.string.settings_images),
        options = ImageLoading.entries,
        selected = selected,
        label = { AnnotatedString(stringResource(it.labelRes)) },
        onSelected = onSelected,
        modifier = modifier,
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
        ChoiceDialog(
            title = stringResource(R.string.settings_images),
            options = ImageLoading.entries,
            selected = ImageLoading.WifiOnly,
            label = { AnnotatedString(stringResource(it.labelRes)) },
            onSelected = {},
            onDismiss = {},
        )
    }
}
