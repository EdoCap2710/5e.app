package io.github.edocap2710.fiveeapp.core.sheet

/** Geometry and kind of one AcroForm field of the PDF being filled (its first widget). */
data class FormBox(
    val name: String,
    val kind: FormFieldKind,
    val page: Int,
    val rect: PdfRect,
    val multiLine: Boolean,
    val align: TextAlign,
    val onStates: Set<String> = emptySet(),
)

/** Text to put in the text field [field]: its new value and the laid-out [parts] of its appearance. */
data class FieldPaint(
    val field: String,
    val value: String,
    val parts: List<BoxLayout>,
)

/** New state of the check box [field]: [onState] when [checked], otherwise off; drawn as a dot over a [circle]. */
data class CheckPaint(
    val field: String,
    val onState: String,
    val checked: Boolean,
    val circle: PrintedCircle? = null,
)

/** The picture [jpeg] shown by the image button [field]. */
class PicturePaint(
    val field: String,
    val jpeg: ByteArray,
)

/** Text drawn on [page] at [rect], where the sheet has no form field. */
data class PagePaint(
    val page: Int,
    val rect: PdfRect,
    val layout: BoxLayout,
)

/**
 * What filling left out: PDF fields the template expects but the PDF lacks, values cut because too long, and values
 * with characters the sheet's font cannot print (replaced by a question mark).
 */
data class FillReport(
    val missingFields: Set<String>,
    val overflowing: Set<SheetField>,
    val unprintable: Set<SheetField> = emptySet(),
)

/** Everything to write into the PDF; text fields and check boxes of the template without a value are cleared. */
data class ComposedSheet(
    val fields: List<FieldPaint>,
    val checks: List<CheckPaint>,
    val pageTexts: List<PagePaint>,
    val report: FillReport,
    val pictures: List<PicturePaint> = emptyList(),
)

/**
 * Turns [SheetValues] into appearances for one PDF: resolves the template's targets against the PDF's [boxes] (by
 * exact name, then by normalised name), lays text out with [fieldFont] (the form's font), [boldFont] (the headings and
 * labels of lists) or [pageFont] (for text drawn on the page), and collects what could not be placed. Pure Kotlin: the PDF library only writes the result.
 */
class SheetComposer(
    private val template: SheetTemplate,
    boxes: Collection<FormBox>,
    private val fieldFont: FontMetrics,
    private val pageFont: FontMetrics,
    private val boldFont: FontMetrics = fieldFont,
) {
    private val byName = boxes.associateBy { it.name }
    private val listFitter = ListFitter(fieldFont, boldFont)

    /** Any part of a list may be in bold: its characters must exist in both fonts. */
    private val listFont =
        object : FontMetrics by fieldFont {
            override fun canEncode(char: Char) = fieldFont.canEncode(char) && boldFont.canEncode(char)
        }
    private val byNormalizedName = boxes.associateBy { SheetDetector.normalize(it.name) }

    /** Lays out [values] (fields the sheet does not have are ignored). */
    fun compose(values: SheetValues): ComposedSheet = Composition(values).run()

    private fun resolve(name: String): FormBox? = byName[name] ?: byNormalizedName[SheetDetector.normalize(name)]

    private inner class Composition(
        private val values: SheetValues,
    ) {
        val fields = mutableListOf<FieldPaint>()
        val checks = mutableListOf<CheckPaint>()
        val pageTexts = mutableListOf<PagePaint>()
        val pictures = mutableListOf<PicturePaint>()
        val missing = linkedSetOf<String>()
        val overflowing = linkedSetOf<SheetField>()
        val unprintable = linkedSetOf<SheetField>()
        val columns = linkedMapOf<FormBox, MutableList<Pair<TextTarget.Column, String>>>()
        val columnOwners = mutableMapOf<TextTarget.Column, SheetField>()

        fun run(): ComposedSheet {
            template.texts.forEach { (field, targets) ->
                val list = values.lists[field]
                val text = values.texts[field] ?: list?.run { compact ?: text }.orEmpty()
                targets.forEach { target ->
                    if (list == null || !list(field, target, list)) text(field, target, text)
                }
            }
            columns.forEach { (box, parts) -> columnField(box, parts) }
            template.marks.forEach { (field, target) -> mark(target, field in values.marks) }
            template.pictures.forEach { (field, name) -> picture(name, values.pictures[field]) }
            return ComposedSheet(fields, checks, pageTexts, FillReport(missing, overflowing, unprintable), pictures)
        }

        private fun picture(
            name: String,
            jpeg: ByteArray?,
        ) {
            val box = resolve(name)?.takeIf { it.kind == FormFieldKind.Button }
            if (box == null) {
                missing += name
            } else if (jpeg != null) {
                pictures += PicturePaint(box.name, jpeg)
            }
        }

        private fun textBox(name: String): FormBox? =
            resolve(name)?.takeIf { it.kind == FormFieldKind.Text }
                ?: null.also { missing += name }

        private fun clean(
            field: SheetField,
            text: String,
            multiLine: Boolean,
            font: FontMetrics,
        ): String {
            val clean = TextSanitizer.clean(text, multiLine, font)
            if (clean.count { it == '?' } > text.count { it == '?' }) unprintable += field
            return clean
        }

        /** Lays [list] out in the box or boxes of [target]; false if they do not hold several lines. */
        private fun list(
            field: SheetField.Text,
            target: TextTarget,
            list: SheetList,
        ): Boolean {
            val names =
                when (target) {
                    is TextTarget.Box -> listOf(target.field)
                    is TextTarget.Flow -> target.fields
                    is TextTarget.Column, is TextTarget.PageText -> return false
                }
            val boxes = names.mapNotNull(::resolve).filter { it.kind == FormFieldKind.Text && it.multiLine }
            if (boxes.size < names.size) return false
            val maxFontSize = (target as? TextTarget.Box)?.maxFontSize ?: TextFitter.DEFAULT_MULTI_LINE_MAX
            val layout = listFitter.fit(clean(field, list), boxes.map { it.size() }, maxFontSize)
            if (layout.overflow) overflowing += field
            boxes.forEachIndexed { index, box ->
                fields += FieldPaint(box.name, layout.texts[index], listOf(layout.boxes[index]))
            }
            return true
        }

        private fun clean(
            field: SheetField,
            list: SheetList,
        ): SheetList {
            fun clean(text: String) = clean(field, text, multiLine = true, font = listFont)
            val lines =
                list.lines.map { line ->
                    when (line) {
                        is SheetLine.Heading -> SheetLine.Heading(clean(line.text))
                        is SheetLine.Item -> SheetLine.Item(clean(line.content), line.label?.let(::clean))
                        is SheetLine.Paragraph -> SheetLine.Paragraph(clean(line.text))
                    }
                }
            return SheetList(lines, list.compact?.let(::clean))
        }

        private fun text(
            field: SheetField.Text,
            target: TextTarget,
            text: String,
        ) {
            when (target) {
                is TextTarget.Box -> {
                    val box = textBox(target.field) ?: return
                    val stacked = target.stacked && !box.multiLine && '\n' in text
                    val clean = clean(field, text, box.multiLine || stacked, fieldFont)
                    val layout =
                        if (stacked) {
                            TextFitter.stacked(
                                clean.split('\n'),
                                box.size(),
                                target.align ?: box.align,
                                fieldFont,
                                target.maxFontSize ?: TextFitter.DEFAULT_SINGLE_LINE_MAX,
                            )
                        } else if (box.multiLine) {
                            TextFitter.multiLine(
                                clean,
                                listOf(box.size()),
                                fieldFont,
                                target.maxFontSize ?: TextFitter.DEFAULT_MULTI_LINE_MAX,
                            )
                        } else {
                            TextFitter.oneOrTwoLines(
                                clean,
                                box.size(),
                                target.align ?: box.align,
                                fieldFont,
                                target.maxFontSize ?: TextFitter.DEFAULT_SINGLE_LINE_MAX,
                            )
                        }
                    if (layout.overflow) overflowing += field
                    // The value of a field for one line has no line breaks.
                    fields += FieldPaint(box.name, if (stacked) clean.replace("\n", ", ") else clean, layout.boxes)
                }

                is TextTarget.Flow -> {
                    val boxes = target.fields.mapNotNull(::textBox)
                    if (boxes.isEmpty()) return
                    val clean = clean(field, text, multiLine = true, font = fieldFont)
                    val layout = TextFitter.multiLine(clean, boxes.map { it.size() }, fieldFont)
                    if (layout.overflow) overflowing += field
                    fields +=
                        boxes.zip(layout.boxes) { box, part ->
                            FieldPaint(box.name, part.runs.joinToString("\n") { it.text }, listOf(part))
                        }
                }

                is TextTarget.Column -> {
                    val box = textBox(target.field) ?: return
                    val parts = columns.getOrPut(box) { mutableListOf() }
                    parts += target to clean(field, text, multiLine = false, font = fieldFont)
                    // The shared field is laid out once all its columns are known; overflow is reported then.
                    columnOwners[target] = field
                }

                is TextTarget.PageText -> {
                    val clean = clean(field, text, multiLine = false, font = pageFont)
                    if (clean.isEmpty()) return
                    val size = BoxSize(target.rect.width, target.rect.height)
                    val layout =
                        TextFitter.singleLine(
                            clean,
                            size,
                            target.align,
                            pageFont,
                            target.maxFontSize ?: TextFitter.DEFAULT_SINGLE_LINE_MAX,
                        )
                    if (layout.overflow) overflowing += field
                    pageTexts += PagePaint(target.page, target.rect, layout.boxes.single())
                }
            }
        }

        private fun columnField(
            box: FormBox,
            parts: List<Pair<TextTarget.Column, String>>,
        ) {
            val sorted = parts.sortedBy { it.first.start }
            val layouts =
                sorted.map { (column, text) ->
                    val left = box.rect.width * column.start
                    val width = box.rect.width * (column.end - column.start)
                    val layout = TextFitter.singleLine(text, BoxSize(width, box.rect.height), TextAlign.Left, fieldFont)
                    if (layout.overflow) columnOwners[column]?.let { overflowing += it }
                    val part = layout.boxes.single()
                    part.copy(runs = part.runs.map { it.copy(x = it.x + left) })
                }
            fields += FieldPaint(box.name, columnValue(box, sorted, layouts), layouts)
        }

        /** The field value of a split field: the parts separated by enough spaces to line up with the columns. */
        private fun columnValue(
            box: FormBox,
            parts: List<Pair<TextTarget.Column, String>>,
            layouts: List<BoxLayout>,
        ): String {
            val space = fieldFont.width(" ").coerceAtLeast(MIN_SPACE_WIDTH)
            val builder = StringBuilder()
            parts.forEachIndexed { index, (column, text) ->
                if (text.isEmpty()) return@forEachIndexed
                if (builder.isNotEmpty()) {
                    val size = layouts[index].fontSize
                    val gap = box.rect.width * column.start - TextFitter.PADDING - fieldFont.width("$builder") * size
                    builder.append(" ".repeat((gap / (space * size)).toInt().coerceAtLeast(1)))
                }
                builder.append(text)
            }
            return builder.toString()
        }

        private fun mark(
            target: MarkTarget,
            checked: Boolean,
        ) {
            when (target) {
                is MarkTarget.CheckBox -> {
                    val box = resolve(target.field)?.takeIf { it.kind == FormFieldKind.CheckBox }
                    val onState =
                        box?.let {
                            if (target.onState in
                                it.onStates
                            ) {
                                target.onState
                            } else {
                                it.onStates.firstOrNull()
                            }
                        }
                    if (box == null || onState == null) {
                        missing += target.field
                        return
                    }
                    checks += CheckPaint(box.name, onState, checked, target.circle)
                }

                is MarkTarget.TextMark -> {
                    val box = textBox(target.field) ?: return
                    val text = if (checked) MarkTarget.TEXT_MARK else ""
                    val layout = TextFitter.singleLine(text, box.size(), TextAlign.Center, fieldFont, TEXT_MARK_SIZE)
                    fields += FieldPaint(box.name, text, layout.boxes)
                }
            }
        }
    }

    private fun FormBox.size() = BoxSize(rect.width, rect.height)

    private companion object {
        const val TEXT_MARK_SIZE = 12f
        const val MIN_SPACE_WIDTH = 0.2f
    }
}
