package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.image.ImageSettings

/** Everything a block renderer needs besides the block itself. */
@Immutable
internal data class RenderContext(
    val callbacks: RenderCallbacks,
    val styles: InlineStyles,
    /** Base style of running text; blocks that change it (quotes, tables) pass a copy down. */
    val textStyle: TextStyle,
    /** Number of enclosing lists, to vary the bullet. */
    val listDepth: Int = 0,
    /** Where images come from and whether they may be loaded. */
    val images: ImageSettings = ImageSettings.Disabled,
    /** Inside a row of another screen ([CompactEntry]): headings are small. */
    val compact: Boolean = false,
)

/** Spacing between sibling blocks. */
internal val BlockSpacing = 12.dp

@Composable
internal fun rememberRenderContext(
    callbacks: RenderCallbacks,
    images: ImageSettings = ImageSettings.Disabled,
): RenderContext {
    val styles = rememberInlineStyles()
    val body = MaterialTheme.typography.bodyLarge
    return remember(callbacks, images, styles, body) {
        RenderContext(
            callbacks = callbacks,
            images = images,
            styles = styles,
            // Generous line height and paragraph line breaking suit long running text; `em` keeps the
            // leading proportional when the user scales the font.
            textStyle = body.copy(lineHeight = 1.5.em, lineBreak = LineBreak.Paragraph),
        )
    }
}

/** Renders [blocks] one below the other. */
@Composable
internal fun RenderBlocks(
    blocks: List<Block>,
    ctx: RenderContext,
    modifier: Modifier = Modifier,
    spacing: Dp = BlockSpacing,
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(spacing)) {
        blocks.forEach { RenderBlock(it, ctx) }
    }
}

@Composable
internal fun RenderBlock(
    block: Block,
    ctx: RenderContext,
) {
    when (block) {
        is Block.Paragraph -> InlineText(block.content, ctx)
        is Block.Section -> SectionBlock(block, ctx)
        is Block.ListBlock -> ListBlock(block, ctx)
        is Block.Table -> TableBlock(block, ctx)
        is Block.Inset -> InsetBlock(block, ctx)
        is Block.Quote -> QuoteBlock(block, ctx)
        Block.Rule -> RuleBlock()
        is Block.Image -> ImageBlock(block, ctx)
    }
}

/**
 * Styled text of [content]. Links and rollable dice are tappable through link annotations (which
 * TalkBack lists as links); each dice span also gets a "Roll ..." accessibility action.
 */
@Composable
internal fun InlineText(
    content: List<Inline>,
    ctx: RenderContext,
    modifier: Modifier = Modifier,
    style: TextStyle = ctx.textStyle,
    textAlign: TextAlign = TextAlign.Unspecified,
) {
    val text = remember(content, ctx.styles, ctx.callbacks) { buildInline(content, ctx.styles, ctx.callbacks) }
    InlineText(text, modifier, style, textAlign)
}

@Composable
internal fun InlineText(
    text: AnnotatedString,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.bodyLarge,
    textAlign: TextAlign = TextAlign.Unspecified,
) {
    val resources = LocalResources.current
    val diceActions =
        remember(text, resources) {
            text.getLinkAnnotations(0, text.length).mapNotNull { range ->
                val link = range.item as? LinkAnnotation.Clickable ?: return@mapNotNull null
                if (!link.tag.startsWith(DICE_TAG_PREFIX)) return@mapNotNull null
                val label = resources.getString(R.string.body_roll_dice, text.text.substring(range.start, range.end))
                CustomAccessibilityAction(label) {
                    link.linkInteractionListener?.onClick(link)
                    true
                }
            }
        }
    Text(
        text = text,
        modifier = if (diceActions.isEmpty()) modifier else modifier.semantics { customActions = diceActions },
        style = style,
        textAlign = textAlign,
    )
}
