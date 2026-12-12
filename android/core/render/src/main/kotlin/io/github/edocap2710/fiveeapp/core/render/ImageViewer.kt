package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil3.compose.AsyncImage
import io.github.edocap2710.fiveeapp.core.model.image.ImageAccess

internal const val MAX_ZOOM = 5f
internal const val DOUBLE_TAP_ZOOM = 2.5f

/** Pan and zoom of [ImageViewer]: [scale] ≥ 1 around the centre, then moved by [offset] pixels. */
internal data class ZoomState(
    val scale: Float = 1f,
    val offset: Offset = Offset.Zero,
) {
    /**
     * Applies a pinch ([zoom] factor) and a drag ([pan]) inside a viewport of [size]: the scale stays
     * in 1..[MAX_ZOOM] and the zoomed content never leaves a gap at the viewport edges.
     */
    fun transformed(
        zoom: Float,
        pan: Offset,
        size: Size,
    ): ZoomState {
        val newScale = (scale * zoom).coerceIn(1f, MAX_ZOOM)
        val maxX = size.width * (newScale - 1f) / 2f
        val maxY = size.height * (newScale - 1f) / 2f
        val moved = offset * (newScale / scale) + pan
        return ZoomState(newScale, Offset(moved.x.coerceIn(-maxX, maxX), moved.y.coerceIn(-maxY, maxY)))
    }

    /** Double tap: zooms in on the centre, or back out when already zoomed. */
    fun toggled(): ZoomState = if (scale > 1f) ZoomState() else ZoomState(scale = DOUBLE_TAP_ZOOM)
}

/** Full-screen view of the image at [url]: pinch or double-tap to zoom, drag to pan, back or ✕ to close. */
@Composable
internal fun ImageViewer(
    url: String,
    access: ImageAccess,
    description: String,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        var zoom by remember { mutableStateOf(ZoomState()) }
        var viewport by remember { mutableStateOf(Size.Zero) }
        Box(
            modifier =
                Modifier
                    .fillMaxSize()
                    .background(Color.Black)
                    .onSizeChanged { viewport = it.toSize() }
                    .pointerInput(Unit) { detectTapGestures(onDoubleTap = { zoom = zoom.toggled() }) }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, gestureZoom, _ ->
                            zoom = zoom.transformed(gestureZoom, pan, viewport)
                        }
                    },
        ) {
            AsyncImage(
                model = rememberImageRequest(url, access),
                contentDescription = description,
                contentScale = ContentScale.Fit,
                modifier =
                    Modifier.fillMaxSize().graphicsLayer {
                        scaleX = zoom.scale
                        scaleY = zoom.scale
                        translationX = zoom.offset.x
                        translationY = zoom.offset.y
                    },
            )
            IconButton(
                onClick = onDismiss,
                colors = IconButtonDefaults.iconButtonColors(contentColor = Color.White),
                modifier = Modifier.align(Alignment.TopEnd).safeDrawingPadding().padding(8.dp),
            ) {
                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.body_image_close))
            }
        }
    }
}
