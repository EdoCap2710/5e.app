package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextIndent
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.InsetStyle
import io.github.edocap2710.fiveeapp.core.model.body.ListItem
import io.github.edocap2710.fiveeapp.core.model.body.ListStyle
import io.github.edocap2710.fiveeapp.core.model.body.SectionStyle
import io.github.edocap2710.fiveeapp.core.model.body.plainText

private val HeadingSpacing = 8.dp
private val ListItemSpacing = 6.dp
private val BulletWidth = 20.dp
private val HangIndent = 16.sp
private val HangPadding = 16.dp
private val MarkerBar = 4.dp
private val BoxPadding = 12.dp
private val BoxShape = RoundedCornerShape(12.dp)
private const val MIN_IMAGE_RATIO = 1.6f
private const val MAX_IMAGE_RATIO = 3f
private val Bullets = listOf("•", "–", "◦")

// Contract §4.3: the pipeline caps the section depth at 3.
@Composable
private fun headingStyle(level: Int): TextStyle {
    val typography = MaterialTheme.typography
    val base =
        when (level) {
            0 -> typography.headlineSmall
            1 -> typography.titleLarge
            2 -> typography.titleMedium
            else -> typography.titleSmall
        }
    return base.copy(fontWeight = FontWeight.SemiBold)
}

/** A heading line; [level] sizes it (0 is the largest). */
@Composable
internal fun HeadingText(
    title: List<Inline>,
    level: Int,
    ctx: RenderContext,
    modifier: Modifier = Modifier,
) {
    InlineText(title, ctx, modifier.semantics { heading() }, style = headingStyle(level))
}

@Composable
internal fun SectionBlock(
    section: Block.Section,
    ctx: RenderContext,
) {
    when (section.style) {
        SectionStyle.Heading -> {
            Column(verticalArrangement = Arrangement.spacedBy(HeadingSpacing)) {
                if (section.title.plainText().isNotBlank()) {
                    HeadingText(section.title, section.level, ctx, Modifier.padding(top = HeadingSpacing))
                }
                RenderBlocks(section.blocks, ctx)
            }
        }

        SectionStyle.RunIn -> {
            val blocks = remember(section) { section.blocks.withRunInTitle(section.title) }
            RenderBlocks(blocks, ctx)
        }
    }
}

@Composable
internal fun ListBlock(
    list: Block.ListBlock,
    ctx: RenderContext,
) {
    val inner = ctx.copy(listDepth = ctx.listDepth + 1)
    Column(verticalArrangement = Arrangement.spacedBy(ListItemSpacing)) {
        list.items.forEach { ListItemRow(it, list.style, inner) }
    }
}

@Composable
private fun ListItemRow(
    item: ListItem,
    style: ListStyle,
    ctx: RenderContext,
) {
    val blocks = remember(item) { item.blocks.withRunInTitle(item.title) }
    Row {
        if (style == ListStyle.Bullet) {
            Text(
                text = Bullets[(ctx.listDepth - 1).coerceAtLeast(0) % Bullets.size],
                style = ctx.textStyle,
                // The marker is decoration; the item text carries the meaning.
                modifier = Modifier.width(BulletWidth).clearAndSetSemantics {},
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(ListItemSpacing)) {
            blocks.forEachIndexed { index, block ->
                val first = block as? Block.Paragraph
                if (style == ListStyle.Hang && index == 0 && first != null) {
                    val hanging = ctx.textStyle.copy(textIndent = TextIndent(firstLine = 0.sp, restLine = HangIndent))
                    InlineText(first.content, ctx, style = hanging)
                } else if (style == ListStyle.Hang) {
                    Box(Modifier.padding(start = HangPadding)) { RenderBlock(block, ctx) }
                } else {
                    RenderBlock(block, ctx)
                }
            }
        }
    }
}

@Composable
internal fun RuleBlock() {
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
internal fun InsetBlock(
    inset: Block.Inset,
    ctx: RenderContext,
) {
    val colors = MaterialTheme.colorScheme
    val (container, content, accent) =
        when (inset.style) {
            InsetStyle.Note -> Triple(colors.secondaryContainer, colors.onSecondaryContainer, colors.secondary)
            InsetStyle.ReadAloud -> Triple(colors.tertiaryContainer, colors.onTertiaryContainer, colors.tertiary)
            InsetStyle.Variant -> Triple(colors.surfaceContainerHigh, colors.onSurface, colors.outline)
        }
    val bodyStyle =
        if (inset.style == InsetStyle.ReadAloud) ctx.textStyle.copy(fontStyle = FontStyle.Italic) else ctx.textStyle
    Surface(color = container, contentColor = content, shape = BoxShape, modifier = Modifier.fillMaxWidth()) {
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(MarkerBar).fillMaxHeight().background(accent))
            Column(Modifier.padding(BoxPadding), verticalArrangement = Arrangement.spacedBy(HeadingSpacing)) {
                // The kind of box is also stated in words, not only by colour.
                if (inset.style == InsetStyle.ReadAloud && inset.title.isEmpty()) {
                    Text(
                        text = stringResource(R.string.body_inset_read_aloud),
                        style = MaterialTheme.typography.labelLarge,
                        modifier = Modifier.semantics { heading() },
                    )
                }
                if (inset.title.plainText().isNotBlank()) HeadingText(inset.title, level = 2, ctx = ctx)
                RenderBlocks(inset.blocks, ctx.copy(textStyle = bodyStyle))
            }
        }
    }
}

@Composable
internal fun QuoteBlock(
    quote: Block.Quote,
    ctx: RenderContext,
) {
    val quoteCtx = ctx.copy(textStyle = ctx.textStyle.copy(fontStyle = FontStyle.Italic))
    val attribution =
        remember(quote.by, quote.from, ctx.styles, ctx.callbacks) {
            quoteAttribution(quote, ctx)
        }
    val format = attributionFormat(quote)
    Row(Modifier.height(IntrinsicSize.Min)) {
        Box(Modifier.width(MarkerBar).fillMaxHeight().background(MaterialTheme.colorScheme.outlineVariant))
        Column(Modifier.padding(start = BoxPadding), verticalArrangement = Arrangement.spacedBy(HeadingSpacing)) {
            RenderBlocks(quote.blocks, quoteCtx)
            if (format != null) {
                InlineText(
                    text = formatStyled(format, *attribution.toTypedArray()),
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.End,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

private fun quoteAttribution(
    quote: Block.Quote,
    ctx: RenderContext,
) = listOf(quote.by, quote.from)
    .filter { it.plainText().isNotBlank() }
    .map { buildInline(it, ctx.styles, ctx.callbacks) }

@Composable
private fun attributionFormat(quote: Block.Quote): String? =
    when {
        quote.by.plainText().isNotBlank() && quote.from.plainText().isNotBlank() -> {
            stringResource(R.string.body_quote_attribution_by_from)
        }

        quote.by.plainText().isNotBlank() || quote.from.plainText().isNotBlank() -> {
            stringResource(R.string.body_quote_attribution_single)
        }

        else -> {
            null
        }
    }

/** Placeholder of an image until images are downloaded (phase 6); there is no network access yet. */
@Composable
internal fun ImageBlock(
    image: Block.Image,
    ctx: RenderContext,
) {
    val title = image.title.plainText()
    val description =
        if (title.isBlank()) {
            stringResource(R.string.body_image_untitled)
        } else {
            stringResource(R.string.body_image_titled, title)
        }
    val ratio =
        remember(image.width, image.height) {
            val width = image.width
            val height = image.height
            if (width != null && height != null && width > 0 && height > 0) {
                (width.toFloat() / height).coerceIn(MIN_IMAGE_RATIO, MAX_IMAGE_RATIO)
            } else {
                16f / 9f
            }
        }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratio)
                    .clip(BoxShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, BoxShape)
                    .semantics { contentDescription = description },
        ) {
            Text(
                text = stringResource(R.string.body_image_unavailable),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(BoxPadding).clearAndSetSemantics {},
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
}
