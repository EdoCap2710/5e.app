package io.github.edocap2710.fiveeapp.core.sheet.pdf

import android.content.Context
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.cos.COSName
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.PDResources
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.font.PDFont
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.JPEGFactory
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAnnotationWidget
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceDictionary
import com.tom_roush.pdfbox.pdmodel.interactive.annotation.PDAppearanceStream
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDPushButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTerminalField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDVariableText
import com.tom_roush.pdfbox.util.Matrix
import io.github.edocap2710.fiveeapp.core.sheet.BoxLayout
import io.github.edocap2710.fiveeapp.core.sheet.CheckPaint
import io.github.edocap2710.fiveeapp.core.sheet.FieldPaint
import io.github.edocap2710.fiveeapp.core.sheet.FillReport
import io.github.edocap2710.fiveeapp.core.sheet.FontMetrics
import io.github.edocap2710.fiveeapp.core.sheet.FormBox
import io.github.edocap2710.fiveeapp.core.sheet.FormFieldInfo
import io.github.edocap2710.fiveeapp.core.sheet.FormFieldKind
import io.github.edocap2710.fiveeapp.core.sheet.PagePaint
import io.github.edocap2710.fiveeapp.core.sheet.PdfRect
import io.github.edocap2710.fiveeapp.core.sheet.PicturePaint
import io.github.edocap2710.fiveeapp.core.sheet.PrintedCircle
import io.github.edocap2710.fiveeapp.core.sheet.SheetComposer
import io.github.edocap2710.fiveeapp.core.sheet.SheetDetection
import io.github.edocap2710.fiveeapp.core.sheet.SheetDetector
import io.github.edocap2710.fiveeapp.core.sheet.SheetEdition
import io.github.edocap2710.fiveeapp.core.sheet.SheetTemplate
import io.github.edocap2710.fiveeapp.core.sheet.SheetValues
import io.github.edocap2710.fiveeapp.core.sheet.TextAlign
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.Locale

/** Outcome of [PdfSheetFiller.fill]. */
sealed interface FillResult {
    /** The sheet was recognised and filled; [report] lists what was left out. */
    data class Filled(
        val edition: SheetEdition,
        val report: FillReport,
    ) : FillResult

    /** Nothing was written: the PDF is not a known sheet ([detection] says what it is instead). */
    data class Rejected(
        val detection: SheetDetection,
    ) : FillResult
}

/** Reads and writes the PDF of an official sheet; [PdfSheetFiller] is the real one. */
interface SheetPdf {
    /** Tells which known sheet [pdf] is, without changing it. */
    fun detect(pdf: InputStream): SheetDetection

    /** Fills [pdf] with the [values] for its template and writes the result to [output] when the PDF is a known sheet. */
    fun fill(
        pdf: InputStream,
        values: (SheetTemplate) -> SheetValues,
        output: OutputStream,
    ): FillResult
}

/**
 * Recognises and fills an official blank character sheet imported by the user, with PdfBox-Android.
 *
 * Appearance streams are written for every field (and `NeedAppearances` is cleared), so every viewer shows the
 * values the same way; the text layout comes from [SheetComposer]. Blocking: call from a background thread.
 */
class PdfSheetFiller(
    context: Context,
) : SheetPdf {
    init {
        PDFBoxResourceLoader.init(context.applicationContext)
    }

    override fun detect(pdf: InputStream): SheetDetection =
        withDocument(pdf, { it }) { document -> detect(document, readForm(document)) }

    private fun detect(
        document: PDDocument,
        form: Form,
    ): SheetDetection =
        if (document.documentInformation.getCustomMetadataValue(FILLED_KEY) != null) {
            SheetDetection.AlreadyFilled
        } else {
            SheetDetector.detect(form.boxes.map { FormFieldInfo(it.name, it.kind) })
        }

    override fun fill(
        pdf: InputStream,
        values: (SheetTemplate) -> SheetValues,
        output: OutputStream,
    ): FillResult =
        withDocument(pdf, { FillResult.Rejected(it) }) { document ->
            val form = readForm(document)
            val detection = detect(document, form)
            if (detection !is SheetDetection.Recognized) return@withDocument FillResult.Rejected(detection)
            val acroForm = checkNotNull(form.acroForm)
            val formFont = FormFont.of(acroForm)
            val composed =
                SheetComposer(
                    detection.template,
                    form.boxes,
                    PdfFontMetrics(formFont.font),
                    PdfFontMetrics(PAGE_FONT),
                    PdfFontMetrics(BOLD_FONT),
                ).compose(values(detection.template))
            composed.fields.forEach { paint -> writeText(document, form, formFont, paint) }
            composed.checks.forEach { paint -> writeCheck(document, form, paint) }
            composed.pictures.forEach { paint -> writePicture(document, form, paint) }
            writePageTexts(document, composed.pageTexts)
            acroForm.needAppearances = false
            document.documentInformation.setCustomMetadataValue(FILLED_KEY, "true")
            document.save(output)
            FillResult.Filled(detection.template.edition, composed.report)
        }

    private inline fun <T> withDocument(
        pdf: InputStream,
        unreadable: (SheetDetection.Unreadable) -> T,
        block: (PDDocument) -> T,
    ): T {
        val document =
            try {
                PDDocument.load(pdf, MemoryUsageSetting.setupMixed(MAX_MAIN_MEMORY_BYTES))
            } catch (_: InvalidPasswordException) {
                return unreadable(SheetDetection.Unreadable(SheetDetection.Unreadable.Reason.Encrypted))
            } catch (_: NoClassDefFoundError) {
                // Certificate-encrypted PDFs need BouncyCastle, which this module leaves out (see build.gradle.kts).
                return unreadable(SheetDetection.Unreadable(SheetDetection.Unreadable.Reason.Encrypted))
            } catch (_: IOException) {
                return unreadable(SheetDetection.Unreadable(SheetDetection.Unreadable.Reason.Damaged))
            }
        return document.use(block)
    }

    /** The terminal fields of [document] with the geometry of their first widget. */
    private class Form(
        val acroForm: PDAcroForm?,
        val fields: Map<String, PDTerminalField>,
        val boxes: List<FormBox>,
    )

    private fun readForm(document: PDDocument): Form {
        val acroForm = document.documentCatalog.acroForm ?: return Form(null, emptyMap(), emptyList())
        val pageOfAnnotation = HashMap<COSDictionary, Int>()
        document.pages.forEachIndexed { index, page ->
            page.annotations.forEach { pageOfAnnotation[it.cosObject] = index }
        }
        val fields = LinkedHashMap<String, PDTerminalField>()
        val boxes = mutableListOf<FormBox>()
        acroForm.fieldTree.filterIsInstance<PDTerminalField>().forEach { field ->
            val name = field.fullyQualifiedName ?: return@forEach
            val widget = field.widgets.firstOrNull() ?: return@forEach
            val rect = widget.rectangle ?: return@forEach
            fields[name] = field
            boxes +=
                FormBox(
                    name = name,
                    kind =
                        when (field) {
                            is PDTextField -> FormFieldKind.Text
                            is PDCheckBox -> FormFieldKind.CheckBox
                            is PDPushButton -> FormFieldKind.Button
                            else -> FormFieldKind.Other
                        },
                    page = pageOfAnnotation[widget.cosObject] ?: -1,
                    rect = PdfRect(rect.lowerLeftX, rect.lowerLeftY, rect.upperRightX, rect.upperRightY),
                    multiLine = (field as? PDTextField)?.isMultiline == true,
                    align =
                        when ((field as? PDVariableText)?.q) {
                            PDVariableText.QUADDING_CENTERED -> TextAlign.Center
                            PDVariableText.QUADDING_RIGHT -> TextAlign.Right
                            else -> TextAlign.Left
                        },
                    onStates = (field as? PDCheckBox)?.onValues.orEmpty(),
                )
        }
        return Form(acroForm, fields, boxes)
    }

    private fun writeText(
        document: PDDocument,
        form: Form,
        formFont: FormFont,
        paint: FieldPaint,
    ) {
        val field = form.fields[paint.field] as? PDTextField ?: return
        if (paint.value.isEmpty()) {
            field.cosObject.removeItem(COSName.V)
        } else {
            field.cosObject.setString(COSName.V, paint.value)
        }
        val color = FormFont.colorOperators(field.defaultAppearance)
        field.widgets.forEach { widget ->
            widget.appearance = appearance(document, widget, formFont, color, paint.parts)
        }
    }

    /** A new normal appearance: the widget's previous background (border) plus the laid-out text. */
    private fun appearance(
        document: PDDocument,
        widget: PDAnnotationWidget,
        formFont: FormFont,
        color: String,
        parts: List<BoxLayout>,
    ): PDAppearanceDictionary {
        val rect = widget.rectangle
        val previous = widget.normalAppearanceStream
        val bBox = previous?.bBox ?: PDRectangle(rect.width, rect.height)
        val stream = PDAppearanceStream(document)
        stream.bBox = bBox
        previous?.cosObject?.getDictionaryObject(COSName.MATRIX)?.let { stream.cosObject.setItem(COSName.MATRIX, it) }
        val resources = PDResources(previous?.resources?.cosObject?.let(::COSDictionary) ?: COSDictionary())
        resources.put(formFont.resourceName, formFont.font)
        if (parts.any { part -> part.runs.any { it.bold } }) resources.put(BOLD_FONT_NAME, BOLD_FONT)
        stream.resources = resources

        val content = ByteArrayOutputStream()
        previous?.contents?.use { content.write(backgroundOf(it.readBytes())) }
        val ops = StringBuilder("\n/Tx BMC\nq\n")
        ops
            .append(number(bBox.lowerLeftX + 1))
            .append(' ')
            .append(number(bBox.lowerLeftY + 1))
            .append(' ')
            .append(number(bBox.width - 2))
            .append(' ')
            .append(number(bBox.height - 2))
            .append(" re W n\n")
        val runs = parts.filter { it.runs.isNotEmpty() }
        if (runs.isNotEmpty()) {
            ops.append("BT\n").append(color).append('\n')
            runs.forEach { part ->
                var bold: Boolean? = null
                part.runs.forEach { run ->
                    val font = if (run.bold) BOLD_FONT else formFont.font
                    if (run.bold != bold) {
                        val name = if (run.bold) BOLD_FONT_NAME else formFont.resourceName
                        ops
                            .append('/')
                            .append(name.name)
                            .append(' ')
                            .append(number(part.fontSize))
                            .append(" Tf\n")
                        bold = run.bold
                    }
                    ops
                        .append("1 0 0 1 ")
                        .append(number(bBox.lowerLeftX + run.x))
                        .append(' ')
                        .append(number(bBox.lowerLeftY + run.baseline))
                        .append(" Tm <")
                        .append(font.encode(run.text).toHex())
                        .append("> Tj\n")
                }
            }
            ops.append("ET\n")
        }
        ops.append("Q\nEMC\n")
        content.write(ops.toString().toByteArray(Charsets.US_ASCII))
        stream.contentStream.createOutputStream(COSName.FLATE_DECODE).use { it.write(content.toByteArray()) }
        return PDAppearanceDictionary().apply { setNormalAppearance(stream) }
    }

    private fun writeCheck(
        document: PDDocument,
        form: Form,
        paint: CheckPaint,
    ) {
        val field = form.fields[paint.field] as? PDCheckBox ?: return
        val state = if (paint.checked) paint.onState else OFF
        field.cosObject.setName(COSName.V, state)
        paint.circle?.let { circle ->
            field.widgets.forEach { it.appearance = dotAppearance(document, it, paint.onState, circle) }
        }
        field.widgets.forEach { widget ->
            val appearance = widget.appearance?.normalAppearance?.takeIf { it.isSubDictionary }
            val states =
                appearance
                    ?.subDictionary
                    ?.keys
                    .orEmpty()
                    .map { it.name }
            widget.cosObject.setName(COSName.AS, if (state in states) state else OFF)
            if (appearance != null && OFF !in states) {
                // Android's renderer draws a grey frame around an unchecked box without an appearance.
                val rect = widget.rectangle
                val empty = PDAppearanceStream(document).apply { bBox = PDRectangle(rect.width, rect.height) }
                (appearance.cosObject as COSDictionary).setItem(COSName.Off, empty)
            }
        }
    }

    /** Nothing when off, a dot over the printed [circle] when on: the frame and check mark of the form are left out. */
    private fun dotAppearance(
        document: PDDocument,
        widget: PDAnnotationWidget,
        onState: String,
        circle: PrintedCircle,
    ): PDAppearanceDictionary {
        val rect = widget.rectangle
        val x = circle.x - rect.lowerLeftX
        val y = circle.y - rect.lowerLeftY
        val r = circle.radius
        val k = r * CIRCLE_CURVE
        val dot =
            listOf(
                "q 0 g",
                "${number(x + r)} ${number(y)} m",
                curve(x + r, y + k, x + k, y + r, x, y + r),
                curve(x - k, y + r, x - r, y + k, x - r, y),
                curve(x - r, y - k, x - k, y - r, x, y - r),
                curve(x + k, y - r, x + r, y - k, x + r, y),
                "f Q",
            ).joinToString("\n")
        val states = COSDictionary()
        mapOf(OFF to "", onState to dot).forEach { (state, operators) ->
            val stream = PDAppearanceStream(document).apply { bBox = PDRectangle(rect.width, rect.height) }
            stream.contentStream.createOutputStream().use { it.write(operators.toByteArray(Charsets.US_ASCII)) }
            states.setItem(COSName.getPDFName(state), stream)
        }
        return PDAppearanceDictionary(COSDictionary().apply { setItem(COSName.N, states) })
    }

    /**
     * The picture in the middle of its box, as large as it fits with its own proportions. The 2014 sheet has three
     * identical widgets for it, one over the other: the first is enough.
     */
    private fun writePicture(
        document: PDDocument,
        form: Form,
        paint: PicturePaint,
    ) {
        val widget = (form.fields[paint.field] as? PDPushButton)?.widgets?.firstOrNull() ?: return
        val image = JPEGFactory.createFromByteArray(document, paint.jpeg)
        val box = PDRectangle(widget.rectangle.width, widget.rectangle.height)
        val area = PdfRect(0f, 0f, box.width, box.height).fit(image.width, image.height, PICTURE_MARGIN)
        val stream = PDAppearanceStream(document)
        stream.bBox = box
        val resources = PDResources()
        val name = resources.add(image).name
        stream.resources = resources
        val operators =
            "q ${number(area.width)} 0 0 ${number(area.height)} ${number(area.x0)} ${number(area.y0)} cm /$name Do Q"
        stream.contentStream.createOutputStream().use { it.write(operators.toByteArray(Charsets.US_ASCII)) }
        widget.appearance = PDAppearanceDictionary().apply { setNormalAppearance(stream) }
    }

    private fun curve(vararg points: Float): String = points.joinToString(" ", postfix = " c") { number(it) }

    private fun writePageTexts(
        document: PDDocument,
        paints: List<PagePaint>,
    ) {
        paints.groupBy { it.page }.forEach { (pageIndex, pagePaints) ->
            if (pageIndex !in 0 until document.numberOfPages) return@forEach
            val page = document.getPage(pageIndex)
            PDPageContentStream(document, page, PDPageContentStream.AppendMode.APPEND, true, true).use { stream ->
                stream.setNonStrokingColor(0f, 0f, 0f)
                stream.beginText()
                pagePaints.forEach { paint ->
                    stream.setFont(PAGE_FONT, paint.layout.fontSize)
                    paint.layout.runs.forEach { run ->
                        stream.setTextMatrix(
                            Matrix.getTranslateInstance(
                                paint.rect.x0 + run.x,
                                paint.rect.y0 + run.baseline,
                            ),
                        )
                        stream.showText(run.text)
                    }
                }
                stream.endText()
            }
        }
    }

    /** The font the form's text fields use, as named in the AcroForm default resources. */
    private class FormFont(
        val resourceName: COSName,
        val font: PDFont,
    ) {
        companion object {
            fun of(acroForm: PDAcroForm): FormFont {
                val appearances =
                    sequenceOf(acroForm.defaultAppearance) +
                        acroForm.fieldTree
                            .asSequence()
                            .filterIsInstance<PDTextField>()
                            .map { it.defaultAppearance }
                val resources = acroForm.defaultResources
                appearances.mapNotNull { fontName(it) }.forEach { name ->
                    val font = resources?.getFont(COSName.getPDFName(name))
                    if (font != null) return FormFont(COSName.getPDFName(name), font)
                }
                return FormFont(COSName.getPDFName(FALLBACK_FONT_NAME), PAGE_FONT)
            }

            /** The font resource name of a default appearance string such as "/Helv 0 Tf 0 g". */
            fun fontName(defaultAppearance: String?): String? {
                val tokens = defaultAppearance?.trim()?.split(Regex("\\s+")).orEmpty()
                val tf = tokens.indexOf("Tf")
                return tokens.getOrNull(tf - 2)?.takeIf { tf >= 2 && it.startsWith('/') }?.drop(1)
            }

            /** The colour operators of a default appearance string ("0 g" when it has none). */
            fun colorOperators(defaultAppearance: String?): String {
                val tokens = defaultAppearance?.trim()?.split(Regex("\\s+")).orEmpty()
                val after = tokens.drop(tokens.indexOf("Tf") + 1)
                val colorOps = setOf("g", "rg", "k")
                return if (after.lastOrNull() in colorOps) after.joinToString(" ") else "0 g"
            }
        }
    }

    private companion object {
        const val OFF = "Off"

        /** Keeps a picture clear of the frame printed around its box, in points. */
        const val PICTURE_MARGIN = 6f

        /** Control point distance of the Bezier curves that draw a circle, for a radius of 1. */
        const val CIRCLE_CURVE = 0.5523f

        /** Document information entry that marks a sheet filled by this app. */
        const val FILLED_KEY = "FiveeAppFilled"
        const val FALLBACK_FONT_NAME = "Helv"
        const val MAX_MAIN_MEMORY_BYTES = 64L * 1024 * 1024

        /** Font of text drawn on the page; a getter because PdfBox fonts need [PDFBoxResourceLoader.init] first. */
        val PAGE_FONT: PDFont get() = PDType1Font.HELVETICA

        /** Font of the headings and labels of lists, which the forms do not have. */
        val BOLD_FONT: PDFont get() = PDType1Font.HELVETICA_BOLD
        val BOLD_FONT_NAME: COSName = COSName.getPDFName("FiveeBold")
        val TX_MARKER = "/Tx BMC".toByteArray(Charsets.US_ASCII)

        /** The part of an existing appearance before its marked text content (the border and background). */
        fun backgroundOf(content: ByteArray): ByteArray {
            val index =
                (0..content.size - TX_MARKER.size).firstOrNull { start ->
                    TX_MARKER.indices.all { content[start + it] == TX_MARKER[it] }
                }
            return if (index == null) content else content.copyOf(index)
        }

        fun number(value: Float): String = String.format(Locale.ROOT, "%.2f", value)

        fun ByteArray.toHex(): String = joinToString("") { "%02X".format(Locale.ROOT, it) }
    }
}

/**
 * [FontMetrics] of a PdfBox font.
 *
 * The sheets name their font (Helvetica) without embedding it. Unless its encoding is a plain one, PdfBox then
 * measures whatever font the device has instead, which is not what PDF viewers draw: the metrics come from PdfBox's
 * own Helvetica tables ([reference], bold or not), and characters must exist in both.
 */
internal class PdfFontMetrics(
    private val font: PDFont,
) : FontMetrics {
    private val reference =
        when {
            font.isEmbedded || !font.name.orEmpty().startsWith("Helvetica") -> font
            font.name.startsWith("Helvetica-Bold") -> PDType1Font.HELVETICA_BOLD
            else -> PDType1Font.HELVETICA
        }
    private val encodable = HashMap<Char, Boolean>()

    override fun width(text: String): Float = reference.getStringWidth(text) / FONT_UNITS

    override fun canEncode(char: Char): Boolean =
        encodable.getOrPut(char) { font.encodes(char) && (reference === font || reference.encodes(char)) }

    private fun PDFont.encodes(char: Char): Boolean =
        try {
            encode(char.toString())
            true
        } catch (_: IllegalArgumentException) {
            false
        } catch (_: IOException) {
            false
        }

    private companion object {
        const val FONT_UNITS = 1000f
    }
}
