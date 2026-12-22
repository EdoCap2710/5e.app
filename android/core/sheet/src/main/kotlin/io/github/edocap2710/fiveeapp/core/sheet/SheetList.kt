package io.github.edocap2710.fiveeapp.core.sheet

/** One entry of a [SheetList]; a line break in its text starts a new line of the same entry. */
sealed interface SheetLine {
    /** The entry as plain text. */
    val text: String

    /** The title of the entries below it, in bold and with some room above. */
    data class Heading(
        override val text: String,
    ) : SheetLine

    /** An entry with a bullet, whose further lines are indented; the [label] before it is in bold. */
    data class Item(
        val content: String,
        val label: String? = null,
    ) : SheetLine {
        override val text: String get() = if (label == null) content else "$label: $content"
    }

    /** Running text, such as the player's own words, without a bullet. */
    data class Paragraph(
        override val text: String,
    ) : SheetLine
}

/**
 * A list for a box with several lines, one entry under the other. [compact] is the same list as running text: it
 * takes less room, and is used when the entries would be too small to read under each other.
 */
data class SheetList(
    val lines: List<SheetLine>,
    val compact: String? = null,
) {
    /** The entries as plain text, one per line. */
    val text: String get() = lines.joinToString("\n") { it.text }
}
