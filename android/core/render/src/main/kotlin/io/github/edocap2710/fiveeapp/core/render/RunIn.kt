package io.github.edocap2710.fiveeapp.core.render

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import io.github.edocap2710.fiveeapp.core.model.body.Block
import io.github.edocap2710.fiveeapp.core.model.body.Inline
import io.github.edocap2710.fiveeapp.core.model.body.plainText

private const val TITLE_TERMINATORS = ".:!?"

/**
 * The run-in title of a section or list item (contract §4.3): bold-italic, ended by `.` unless it
 * already ends in `.`, `:`, `!` or `?`, then a space unless the title already ends in one.
 */
internal fun runInTitle(title: List<Inline>): List<Inline> {
    val plain = title.plainText()
    if (plain.isBlank()) return emptyList()
    val terminator = if (plain.trimEnd().last() in TITLE_TERMINATORS) "" else "."
    val separator = if (plain.last().isWhitespace()) "" else " "
    val styled = Inline.Bold(listOf(Inline.Italic(title + Inline.Text(terminator))))
    return if (separator.isEmpty()) listOf(styled) else listOf(styled, Inline.Text(separator))
}

/**
 * Places [title] at the start of the first paragraph of this list; when the list does not start
 * with a paragraph the title becomes a paragraph of its own. Without a title the list is unchanged.
 */
internal fun List<Block>.withRunInTitle(title: List<Inline>): List<Block> {
    val run = runInTitle(title)
    if (run.isEmpty()) return this
    val first = firstOrNull()
    return if (first is Block.Paragraph) {
        listOf(Block.Paragraph(run + first.content)) + drop(1)
    } else {
        listOf<Block>(Block.Paragraph(run)) + this
    }
}

private val PLACEHOLDER = Regex("%(\\d+)\\$" + "s")

/**
 * Fills the `%1$s`-style placeholders of [format] with [args] while keeping their styles and links,
 * which `String.format` would flatten. An unknown placeholder index is left out.
 */
internal fun formatStyled(
    format: String,
    vararg args: AnnotatedString,
): AnnotatedString =
    buildAnnotatedString {
        var cursor = 0
        PLACEHOLDER.findAll(format).forEach { match ->
            append(format.substring(cursor, match.range.first))
            args.getOrNull(match.groupValues[1].toInt() - 1)?.let { append(it) }
            cursor = match.range.last + 1
        }
        append(format.substring(cursor))
    }
