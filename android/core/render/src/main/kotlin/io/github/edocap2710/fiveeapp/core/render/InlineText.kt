package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.LinkInteractionListener
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.em
import io.github.edocap2710.fiveeapp.core.model.body.Inline

/** Tag prefix of the link annotation of an internal link; the rest is the entry id. */
internal const val LINK_TAG_PREFIX = "link:"

/** Tag prefix of the link annotation of a rollable dice span; the rest is the expression. */
internal const val DICE_TAG_PREFIX = "dice:"

/** Tag prefix of the link annotation of an external link; the rest is the href. */
internal const val URL_TAG_PREFIX = "url:"

/** Span styles used to turn inline spans into an [AnnotatedString]; derived from the theme in the UI. */
@Immutable
internal data class InlineStyles(
    val link: SpanStyle = SpanStyle(textDecoration = TextDecoration.Underline),
    val dice: SpanStyle = SpanStyle(fontWeight = FontWeight.SemiBold),
    val code: SpanStyle = SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 0.9.em),
    val note: SpanStyle = SpanStyle(fontStyle = FontStyle.Italic),
    /** Background of a focused or pressed link or dice span. */
    val highlight: Color = Color.Unspecified,
)

@Composable
internal fun rememberInlineStyles(): InlineStyles {
    val colors = MaterialTheme.colorScheme
    return remember(colors) {
        InlineStyles(
            link = SpanStyle(color = colors.primary, textDecoration = TextDecoration.Underline),
            dice =
                SpanStyle(
                    color = colors.onTertiaryContainer,
                    fontWeight = FontWeight.SemiBold,
                    background = colors.tertiaryContainer.copy(alpha = DICE_BACKGROUND_ALPHA),
                ),
            code = SpanStyle(fontFamily = FontFamily.Monospace, fontSize = 0.9.em, background = colors.surfaceVariant),
            note = SpanStyle(fontStyle = FontStyle.Italic, color = colors.onSurfaceVariant),
            highlight = colors.primary.copy(alpha = HIGHLIGHT_ALPHA),
        )
    }
}

private const val DICE_BACKGROUND_ALPHA = 0.6f
private const val HIGHLIGHT_ALPHA = 0.2f
private val SmallCapsSize = 0.8.em
private val ScriptSize = 0.75.em

/** Builds the styled, tappable text of [content]; links and rollable dice report to [callbacks]. */
internal fun buildInline(
    content: List<Inline>,
    styles: InlineStyles,
    callbacks: RenderCallbacks,
): AnnotatedString = buildAnnotatedString { InlineAppender(this, styles, callbacks).append(content, smallCaps = false) }

private class InlineAppender(
    private val builder: AnnotatedString.Builder,
    private val styles: InlineStyles,
    private val callbacks: RenderCallbacks,
) {
    fun append(
        content: List<Inline>,
        smallCaps: Boolean,
    ) {
        content.forEach { inline ->
            when (inline) {
                is Inline.Text -> appendText(inline.value, smallCaps)
                is Inline.Span -> appendSpan(inline, smallCaps)
            }
        }
    }

    private fun appendText(
        text: String,
        smallCaps: Boolean,
    ) {
        if (!smallCaps) {
            builder.append(text)
            return
        }
        // Compose has no small-caps style and common fonts lack the `smcp` feature: shrink the capitals
        // that replace lowercase letters.
        var start = 0
        while (start < text.length) {
            val lower = text[start].isLowerCase()
            var end = start + 1
            while (end < text.length && text[end].isLowerCase() == lower) end++
            val run = text.substring(start, end)
            if (lower) {
                builder.withStyle(SpanStyle(fontSize = SmallCapsSize)) { append(run.uppercase()) }
            } else {
                builder.append(run)
            }
            start = end
        }
    }

    private fun appendSpan(
        span: Inline.Span,
        smallCaps: Boolean,
    ) {
        when (span) {
            is Inline.Bold -> styled(SpanStyle(fontWeight = FontWeight.Bold), span, smallCaps)
            is Inline.Italic -> styled(SpanStyle(fontStyle = FontStyle.Italic), span, smallCaps)
            is Inline.Strike -> styled(SpanStyle(textDecoration = TextDecoration.LineThrough), span, smallCaps)
            is Inline.Underline -> styled(SpanStyle(textDecoration = TextDecoration.Underline), span, smallCaps)
            is Inline.Superscript -> styled(script(BaselineShift.Superscript), span, smallCaps)
            is Inline.Subscript -> styled(script(BaselineShift.Subscript), span, smallCaps)
            is Inline.Code -> styled(styles.code, span, smallCaps)
            is Inline.SmallCaps -> append(span.content, smallCaps = true)
            is Inline.Note -> styled(styles.note, span, smallCaps)
            is Inline.Link -> appendLink(span, smallCaps)
            is Inline.ExternalLink -> appendExternalLink(span, smallCaps)
            is Inline.Dice -> appendDice(span, smallCaps)
        }
    }

    private fun script(shift: BaselineShift) = SpanStyle(baselineShift = shift, fontSize = ScriptSize)

    private fun styled(
        style: SpanStyle,
        span: Inline.Span,
        smallCaps: Boolean,
    ) = builder.withStyle(style) { append(span.content, smallCaps) }

    private fun linkStyles(base: SpanStyle) =
        TextLinkStyles(
            style = base,
            focusedStyle = SpanStyle(background = styles.highlight),
            pressedStyle = SpanStyle(background = styles.highlight),
        )

    private fun appendLink(
        link: Inline.Link,
        smallCaps: Boolean,
    ) {
        val annotation =
            LinkAnnotation.Clickable(
                tag = LINK_TAG_PREFIX + link.id.value,
                styles = linkStyles(styles.link),
                linkInteractionListener = LinkInteractionListener { callbacks.onLinkClick(link.id) },
            )
        builder.withLink(annotation) { append(link.content, smallCaps) }
    }

    private fun appendExternalLink(
        link: Inline.ExternalLink,
        smallCaps: Boolean,
    ) {
        if (!link.href.isWebUrl()) {
            append(link.content, smallCaps)
            return
        }
        val annotation =
            LinkAnnotation.Clickable(
                tag = URL_TAG_PREFIX + link.href,
                styles = linkStyles(styles.link),
                linkInteractionListener = LinkInteractionListener { callbacks.onUrlClick(link.href) },
            )
        builder.withLink(annotation) { append(link.content, smallCaps) }
    }

    private fun appendDice(
        dice: Inline.Dice,
        smallCaps: Boolean,
    ) {
        val expression = dice.expression
        if (expression == null || !callbacks.rollableDice) {
            // Shown but not rollable (contract §4.7), or with nowhere to roll.
            if (dice.content.isEmpty() && expression != null) {
                appendText(expression, smallCaps)
            } else {
                append(dice.content, smallCaps)
            }
            return
        }
        val annotation =
            LinkAnnotation.Clickable(
                tag = DICE_TAG_PREFIX + expression,
                styles = linkStyles(styles.dice),
                linkInteractionListener =
                    LinkInteractionListener {
                        callbacks.onDiceClick(expression)
                        callbacks.onDiceSpanClick(dice)
                    },
            )
        builder.withLink(annotation) {
            if (dice.content.isEmpty()) append(expression) else append(dice.content, smallCaps)
        }
    }
}

private fun String.isWebUrl(): Boolean =
    startsWith("https://", ignoreCase = true) || startsWith("http://", ignoreCase = true)
