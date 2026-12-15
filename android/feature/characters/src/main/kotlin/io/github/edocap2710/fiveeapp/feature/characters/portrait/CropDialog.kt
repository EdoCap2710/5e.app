package io.github.edocap2710.fiveeapp.feature.characters.portrait

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImagePainter
import coil3.compose.rememberAsyncImagePainter
import io.github.edocap2710.fiveeapp.core.data.character.PortraitCrop
import io.github.edocap2710.fiveeapp.core.ui.theme.FiveeTheme
import io.github.edocap2710.fiveeapp.feature.characters.R

/** Lets the player choose the square of the picture at [uri] that becomes the portrait. */
@Composable
internal fun CropDialog(
    uri: String,
    onCrop: (PortraitCrop) -> Unit,
    onCancel: () -> Unit,
    onUnreadable: () -> Unit,
) {
    val context = LocalContext.current
    val painter = rememberAsyncImagePainter(pictureRequest(context, uri).build())
    val loaded by painter.state.collectAsStateWithLifecycle()
    val currentOnUnreadable by rememberUpdatedState(onUnreadable)
    LaunchedEffect(loaded) { if (loaded is AsyncImagePainter.State.Error) currentOnUnreadable() }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize()) {
            CropContent(painter.takeIf { loaded is AsyncImagePainter.State.Success }, onCrop, onCancel)
        }
    }
}

private val cropViewSaver =
    listSaver<CropView?, Float>(
        save = { view -> view?.run { listOf(aspect, zoom, x, y) }.orEmpty() },
        restore = { if (it.isEmpty()) null else CropView(it[0], it[1], it[2], it[3]) },
    )

@Composable
private fun CropContent(
    picture: Painter?,
    onCrop: (PortraitCrop) -> Unit,
    onCancel: () -> Unit,
) {
    var saved by rememberSaveable(stateSaver = cropViewSaver) { mutableStateOf(null) }
    val size = picture?.intrinsicSize?.takeIf { it.isSpecified && it.minDimension > 0 }
    val view = size?.let { saved ?: CropView(aspect = it.width / it.height) }
    Column(
        Modifier.safeDrawingPadding().padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            stringResource(R.string.portrait_crop),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.fillMaxWidth(),
        )
        BoxWithConstraints(
            Modifier.weight(1f).fillMaxWidth().padding(vertical = 16.dp),
            contentAlignment = Alignment.Center,
        ) {
            val side = minOf(maxWidth, maxHeight, MaxWindow)
            if (picture == null || view == null) {
                CircularProgressIndicator()
            } else {
                CropWindow(picture, view, { saved = it }, Modifier.size(side))
            }
        }
        Column(Modifier.widthIn(max = MaxWindow), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(R.string.portrait_crop_hint),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            ZoomSlider(view?.zoom ?: 1f, { zoom -> if (view != null) saved = view.moved(factor = zoom / view.zoom) })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onCancel) { Text(stringResource(R.string.characters_cancel)) }
                Button(onClick = { view?.let { onCrop(it.crop()) } }, enabled = view != null) {
                    Text(stringResource(R.string.portrait_use))
                }
            }
        }
    }
}

/** Shows the [zoom], also while the fingers change it on the picture, and changes it for who cannot pinch. */
@Composable
private fun ZoomSlider(
    zoom: Float,
    onZoom: (Float) -> Unit,
) {
    val label = stringResource(R.string.portrait_zoom)
    val state = remember { SliderState(zoom, trackRange = 1f..CropView.MAX_ZOOM) }
    LaunchedEffect(zoom) { state.value = zoom }
    Slider(
        state = state,
        onValueChange = onZoom,
        modifier = Modifier.semantics { contentDescription = label },
    )
}

private val MaxWindow = 480.dp

/** The square window on the [picture], moved and zoomed with the fingers. */
@Composable
private fun CropWindow(
    picture: Painter,
    view: CropView,
    onChange: (CropView) -> Unit,
    modifier: Modifier = Modifier,
) {
    val current by rememberUpdatedState(view)
    val currentOnChange by rememberUpdatedState(onChange)
    val description = stringResource(R.string.portrait_title)
    Box(modifier.clip(MaterialTheme.shapes.large)) {
        Canvas(
            Modifier
                .fillMaxSize()
                .semantics { contentDescription = description }
                .pointerInput(Unit) {
                    detectTransformGestures { centroid, pan, zoom, _ ->
                        val side = size.width.toFloat()
                        val next =
                            current.moved(
                                dx = pan.x / side,
                                dy = pan.y / side,
                                factor = zoom,
                                pivotX = centroid.x / side - 0.5f,
                                pivotY = centroid.y / side - 0.5f,
                            )
                        currentOnChange(next)
                    }
                },
        ) {
            val side = size.width
            val drawn = Size(view.width * side, view.height * side)
            translate(center.x + view.x * side - drawn.width / 2, center.y + view.y * side - drawn.height / 2) {
                with(picture) { draw(drawn) }
            }
        }
    }
}

@PreviewLightDark
@Composable
private fun CropContentPreview() {
    FiveeTheme(dynamicColor = false) {
        Surface { CropContent(ColorPainter(MaterialTheme.colorScheme.tertiary), onCrop = {}, onCancel = {}) }
    }
}
