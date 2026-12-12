package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.image.ImageSettings

/** Layout constants shared by [BodyContent] and [HeaderCard]. */
object RenderDefaults {
    /** Widest the text column grows; on wider windows the content is centred (about 70 characters per line). */
    val MaxContentWidth: Dp = 720.dp
}

/**
 * Renders the blocks of an entry body (contract §4.3): the public entry point of `:core:render`.
 *
 * Paragraphs, sections, lists, tables, insets, quotes and rules are drawn with Material 3 typography;
 * inline spans become one styled text, links and rollable dice are tappable and report to [callbacks].
 * Images are loaded as [images] allows (not shown at all when it is disabled, the default). The column is at most [RenderDefaults.MaxContentWidth] wide and centred, and
 * does not scroll: place it in a scrolling container (use [bodyContentItems] inside a lazy list for
 * very long bodies).
 */
@Composable
fun BodyContent(
    blocks: List<Block>,
    modifier: Modifier = Modifier,
    callbacks: RenderCallbacks = RenderCallbacks(),
    images: ImageSettings = ImageSettings.Disabled,
) {
    val ctx = rememberRenderContext(callbacks, images)
    Box(modifier = modifier, contentAlignment = Alignment.TopCenter) {
        RenderBlocks(blocks, ctx, Modifier.widthIn(max = RenderDefaults.MaxContentWidth).fillMaxWidth())
    }
}

/**
 * Adds one lazy item per top-level block, so that a very long body (a class, a long monster list) is
 * composed only as it scrolls into view. Each item gets the same width limit and spacing as [BodyContent].
 */
fun LazyListScope.bodyContentItems(
    blocks: List<Block>,
    callbacks: RenderCallbacks = RenderCallbacks(),
    images: ImageSettings = ImageSettings.Disabled,
) {
    items(blocks.size) { index ->
        val ctx = rememberRenderContext(callbacks, images)
        Box(Modifier.fillMaxWidth().padding(bottom = BlockSpacing), contentAlignment = Alignment.TopCenter) {
            Box(Modifier.widthIn(max = RenderDefaults.MaxContentWidth).fillMaxWidth()) {
                RenderBlock(blocks[index], ctx)
            }
        }
    }
}
