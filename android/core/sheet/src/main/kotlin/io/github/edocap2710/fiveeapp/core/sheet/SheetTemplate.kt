package io.github.edocap2710.fiveeapp.core.sheet

/** The rules a blank sheet is made for. */
enum class SheetEdition { Sheet2014, Sheet2024 }

/** The blank sheets the app knows how to fill: the same printed sheet comes with different form fields. */
enum class SheetLayout(
    val edition: SheetEdition,
) {
    /** The official fillable sheet of the 2014 rules. */
    Sheet2014(SheetEdition.Sheet2014),

    /** The official fillable sheet of the 2024 rules. */
    Sheet2024(SheetEdition.Sheet2024),

    /** The 2024 sheet at the size of the book, which is published without fields, with fields added. */
    Sheet2024Book(SheetEdition.Sheet2024),
}

/**
 * Values to write into a sheet: text or a list per text field, the set of marked fields and the JPEG of each
 * picture; anything else is left empty.
 */
data class SheetValues(
    val texts: Map<SheetField.Text, String> = emptyMap(),
    val marks: Set<SheetField.Mark> = emptySet(),
    val pictures: Map<SheetField.Picture, ByteArray> = emptyMap(),
    val lists: Map<SheetField.Text, SheetList> = emptyMap(),
) {
    /** What is written in [field], as plain text. */
    fun text(field: SheetField.Text): String? = texts[field] ?: lists[field]?.text
}

/** Horizontal alignment of text inside its box. */
enum class TextAlign { Left, Center, Right }

/** A rectangle in PDF user space (points, origin at the bottom left of the page). */
data class PdfRect(
    val x0: Float,
    val y0: Float,
    val x1: Float,
    val y1: Float,
) {
    init {
        require(x1 >= x0 && y1 >= y0) { "inverted rectangle: $this" }
    }

    val width: Float get() = x1 - x0
    val height: Float get() = y1 - y0

    /**
     * The largest rectangle with the proportions of [pictureWidth] x [pictureHeight] inside this one, [margin] away
     * from its edges, in the middle.
     */
    fun fit(
        pictureWidth: Int,
        pictureHeight: Int,
        margin: Float,
    ): PdfRect {
        require(pictureWidth > 0 && pictureHeight > 0) { "empty picture: $pictureWidth x $pictureHeight" }
        val scale = minOf((width - 2 * margin) / pictureWidth, (height - 2 * margin) / pictureHeight).coerceAtLeast(0f)
        val halfWidth = pictureWidth * scale / 2
        val halfHeight = pictureHeight * scale / 2
        val x = (x0 + x1) / 2
        val y = (y0 + y1) / 2
        return PdfRect(x - halfWidth, y - halfHeight, x + halfWidth, y + halfHeight)
    }
}

/** Where the text of a [SheetField.Text] goes in the PDF. */
sealed interface TextTarget {
    /**
     * The whole AcroForm text field [field]. [align] overrides the field's own alignment and [maxFontSize] the
     * default cap, for boxes that are meant to hold one big number. A [stacked] box shows several lines of text one
     * above the other even if the form means it for one.
     */
    data class Box(
        val field: String,
        val align: TextAlign? = null,
        val maxFontSize: Float? = null,
        val stacked: Boolean = false,
    ) : TextTarget

    /** One text running through several multi-line fields in order, at a single font size. */
    data class Flow(
        val fields: List<String>,
    ) : TextTarget {
        init {
            require(fields.size >= 2) { "a flow needs at least two fields" }
        }
    }

    /**
     * The horizontal slice from [start] to [end] (fractions of the width) of a single-line field that the sheet's
     * artwork splits between two labels.
     */
    data class Column(
        val field: String,
        val start: Float,
        val end: Float,
    ) : TextTarget {
        init {
            require(start in 0f..1f && end in 0f..1f && start < end) { "bad column [$start, $end]" }
        }
    }

    /** A spot of [page] where the sheet has a printed blank but no form field: the text is drawn on the page. */
    data class PageText(
        val page: Int,
        val rect: PdfRect,
        val align: TextAlign = TextAlign.Center,
        val maxFontSize: Float? = null,
    ) : TextTarget
}

/** Where a [SheetField.Mark] goes in the PDF. */
sealed interface MarkTarget {
    /**
     * The AcroForm check box [field], switched to its appearance state [onState] when marked. With a [circle], the
     * check box only shows a filled dot over that circle printed on the page, instead of the form's own mark.
     */
    data class CheckBox(
        val field: String,
        val onState: String,
        val circle: PrintedCircle? = null,
    ) : MarkTarget

    /** A text field that the sheet uses as a mark: it gets [TEXT_MARK] when marked. */
    data class TextMark(
        val field: String,
    ) : MarkTarget

    companion object {
        /** Text written into a [TextMark] field when marked. */
        const val TEXT_MARK = "X"
    }
}

/** A circle printed on the page, in PDF points from the bottom left: where a proficiency is marked. */
data class PrintedCircle(
    val x: Float,
    val y: Float,
    val radius: Float,
)

/**
 * How one official blank sheet is filled: the PDF target(s) of every semantic field it has (for a picture the name
 * of its image button), and the PDF fields it has on purpose no semantic field for ([ignoredFields], name to reason).
 *
 * Every AcroForm field of the blank sheet is either a target or ignored, which the unit tests check against the
 * committed field inventory; [fieldNames] is therefore the sheet's fingerprint for [SheetDetector].
 */
class SheetTemplate(
    val layout: SheetLayout,
    val texts: Map<SheetField.Text, List<TextTarget>>,
    val marks: Map<SheetField.Mark, MarkTarget>,
    val ignoredFields: Map<String, String>,
    val pictures: Map<SheetField.Picture, String> = emptyMap(),
) {
    val edition: SheetEdition get() = layout.edition

    /** Every AcroForm field name the blank sheet has. */
    val fieldNames: Set<String> =
        buildSet {
            texts.values.flatten().forEach { target ->
                when (target) {
                    is TextTarget.Box -> add(target.field)
                    is TextTarget.Flow -> addAll(target.fields)
                    is TextTarget.Column -> add(target.field)
                    is TextTarget.PageText -> Unit
                }
            }
            marks.values.forEach { target ->
                when (target) {
                    is MarkTarget.CheckBox -> add(target.field)
                    is MarkTarget.TextMark -> add(target.field)
                }
            }
            addAll(pictures.values)
            addAll(ignoredFields.keys)
        }

    /** Number of rows of the attack table. */
    val attackRows: Int = texts.keys.filterIsInstance<AttackCell>().maxOfOrNull { it.row + 1 } ?: 0

    /** Boxes for magic items the character is attuned to; 0 on the 2014 sheet. */
    val attunementSlots: Int = texts.keys.count { it is AttunedItem }

    /** 2014: spell rows per level (0 = cantrips); empty for sheets with a single spell list. */
    val spellRowsByLevel: Map<Int, Int> =
        texts.keys
            .filterIsInstance<SpellByLevelName>()
            .groupBy { it.level }
            .mapValues { (_, cells) -> cells.size }
            .toSortedMap()

    /** 2024: rows of the spell list; 0 for sheets with spells grouped by level. */
    val spellListRows: Int = texts.keys.filterIsInstance<SpellListCell>().maxOfOrNull { it.row + 1 } ?: 0

    /** 2024: expended-slot marks per spell level; empty when the sheet tracks expended slots as text. */
    val slotMarksByLevel: Map<Int, Int> =
        marks.keys
            .filterIsInstance<SpellSlotExpendedMark>()
            .groupBy { it.level }
            .mapValues { (_, cells) -> cells.size }
            .toSortedMap()

    /** Whether the sheet has [field]. */
    fun supports(field: SheetField): Boolean = field in texts || field in marks || field in pictures
}

/** The templates of every known sheet. */
object SheetTemplates {
    /** All known sheets, in detection order. */
    val all: List<SheetTemplate> by lazy { listOf(Sheet2014.template, Sheet2024.template, Sheet2024Book.template) }

    /** The template of [layout]. */
    fun of(layout: SheetLayout): SheetTemplate = all.first { it.layout == layout }
}
