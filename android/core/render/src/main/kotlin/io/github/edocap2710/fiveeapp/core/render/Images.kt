package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.compose.AsyncImagePainter
import coil3.compose.LocalPlatformContext
import coil3.compose.rememberAsyncImagePainter
import coil3.request.CachePolicy
import coil3.request.ImageRequest
import coil3.request.crossfade
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.plainText
import io.github.edocap2710.fiveeapp.core.model.image.ImageAccess

private val ImageShape = RoundedCornerShape(12.dp)

/** Tall images are narrowed so that one never fills more than about a phone screen. */
private val MaxImageHeight = 480.dp

/** Default size of a monster token in the header. */
private val TokenSize: Dp = 88.dp

/** Ratio used when the contract gives no size (a few deity symbols). */
private const val DEFAULT_IMAGE_RATIO = 4f / 3f
private const val MIN_IMAGE_RATIO = 0.25f
private const val MAX_IMAGE_RATIO = 6f

/** Width / height of an image of [width] x [height] pixels, clamped; a default when either is unknown. */
internal fun imageRatio(
    width: Int?,
    height: Int?,
): Float =
    if (width != null && height != null && width > 0 && height > 0) {
        (width.toFloat() / height).coerceIn(MIN_IMAGE_RATIO, MAX_IMAGE_RATIO)
    } else {
        DEFAULT_IMAGE_RATIO
    }

/** Where a remote image stands: loading, shown, or not shown (offline, failed, or not cached under "Wi-Fi only"). */
private enum class LoadState { Loading, Shown, Failed }

/**
 * An `img` block (contract §4.3) loaded from `meta.image_base_url`. The box takes the image's aspect
 * ratio before the bytes arrive, so the page does not jump; tapping a loaded image opens [ImageViewer].
 * When images are off the block is not shown at all; when loading fails a quiet note takes its place.
 */
@Composable
internal fun ImageBlock(
    image: Block.Image,
    ctx: RenderContext,
) {
    val url = ctx.images.url(image.path) ?: return
    val title = image.title.plainText()
    val description =
        if (title.isBlank()) {
            stringResource(R.string.body_image_untitled)
        } else {
            stringResource(R.string.body_image_titled, title)
        }
    val ratio = remember(image.width, image.height) { imageRatio(image.width, image.height) }
    var viewerOpen by rememberSaveable(url) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            RemoteImage(
                url = url,
                access = ctx.images.access,
                description = description,
                shape = ImageShape,
                onOpen = { viewerOpen = true },
                modifier = Modifier.widthIn(max = MaxImageHeight * ratio).fillMaxWidth().aspectRatio(ratio),
                failedNote = true,
            )
        }
        if (title.isNotBlank()) {
            InlineText(image.title, ctx, style = MaterialTheme.typography.bodyMedium)
        }
        image.credit?.takeIf { it.isNotBlank() }?.let {
            Text(
                text = stringResource(R.string.body_image_credit, it),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (viewerOpen) {
        ImageViewer(
            url = url,
            access = ctx.images.access,
            description = description,
            onDismiss = { viewerOpen = false },
        )
    }
}

/** A monster token (contract §5.3), [size] square; tapping it opens [ImageViewer]. */
@Composable
internal fun TokenImage(
    path: String,
    ctx: RenderContext,
    modifier: Modifier = Modifier,
    size: Dp = TokenSize,
) {
    val url = ctx.images.url(path) ?: return
    val description = stringResource(R.string.body_token)
    var viewerOpen by rememberSaveable(url) { mutableStateOf(false) }
    RemoteImage(
        url = url,
        access = ctx.images.access,
        description = description,
        shape = CircleShape,
        onOpen = { viewerOpen = true },
        modifier = modifier.size(size),
        failedNote = false,
    )
    if (viewerOpen) {
        ImageViewer(
            url = url,
            access = ctx.images.access,
            description = description,
            onDismiss = { viewerOpen = false },
        )
    }
}

/**
 * [url] drawn into a box whose size the caller fixes. A tinted [shape] stands in while it loads and
 * when it cannot be shown; with [failedNote] a short text says why.
 */
@Composable
private fun RemoteImage(
    url: String,
    access: ImageAccess,
    description: String,
    shape: Shape,
    onOpen: () -> Unit,
    failedNote: Boolean,
    modifier: Modifier = Modifier,
) {
    val painter = rememberAsyncImagePainter(rememberImageRequest(url, access), contentScale = ContentScale.Fit)
    val painterState by painter.state.collectAsState()
    val state =
        when (painterState) {
            is AsyncImagePainter.State.Success -> LoadState.Shown
            is AsyncImagePainter.State.Error -> LoadState.Failed
            else -> LoadState.Loading
        }
    val shown = state == LoadState.Shown
    val openLabel = stringResource(R.string.body_image_open)
    Box(
        contentAlignment = Alignment.Center,
        modifier =
            modifier
                .clip(shape)
                .then(
                    if (shown) {
                        Modifier.clickable(onClickLabel = openLabel, role = Role.Button, onClick = onOpen)
                    } else {
                        Modifier.background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    },
                ).semantics { contentDescription = description },
    ) {
        Image(
            painter = painter,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
        if (failedNote && state == LoadState.Failed) {
            Text(
                text =
                    stringResource(
                        if (access ==
                            ImageAccess.CacheOnly
                        ) {
                            R.string.body_image_wifi_only
                        } else {
                            R.string.body_image_unavailable
                        },
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp).clearAndSetSemantics {},
            )
        }
    }
}

/** An image request for [url] that may use the network only when [access] allows it. */
@Composable
internal fun rememberImageRequest(
    url: String,
    access: ImageAccess,
): ImageRequest {
    val context = LocalPlatformContext.current
    return remember(context, url, access) {
        ImageRequest
            .Builder(context)
            .data(url)
            .networkCachePolicy(if (access == ImageAccess.Network) CachePolicy.ENABLED else CachePolicy.DISABLED)
            .crossfade(true)
            .build()
    }
}
